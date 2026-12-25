package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun tasksColRef(uid: String) = userDocRef(uid).collection("tasks")
    private fun photosColRef(uid: String) = userDocRef(uid).collection("progressPhotos")

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTasks(): Flow<List<TaskItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            tasksColRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<TaskItem> { it.completed }
                                .thenBy { it.priority }
                                .thenBy { it.dueDate.ifBlank { "9999-99-99" } }
                                .thenBy { it.dueTime.ifBlank { "99:99" } }
                                .thenByDescending { it.clientCreatedAt }
                        )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProgressPhotos(): Flow<List<ProgressPhoto>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/progressPhotos"
        emitAll(
            photosColRef(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProgressPhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.date }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "ownerId" to uid,
                    "loc" to LocationSetting().toMap(),
                    "shiftHours" to ShiftHours().toMap(),
                    "prayerAlerts" to PrayerAlerts().toMap(),
                    "shifts" to emptyMap<String, String>(),
                    "shiftPartners" to emptyMap<String, List<String>>(),
                    "workoutDoneMap" to emptyMap<String, Boolean>(),
                    "widgets" to DEFAULT_WIDGET_ORDER,
                    "compactWidgets" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val allowed = setOf(
                "loc", "shiftHours", "prayerAlerts", "shifts",
                "shiftPartners", "workoutDoneMap", "widgets", "compactWidgets"
            )
            val safe = fields.filterKeys { it in allowed }.toMutableMap()
            safe["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(safe).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(task: TaskItem): Result<String> {
        var path = "users/unauthenticated/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = task.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Judul tugas tidak boleh kosong." }
            val ref = tasksColRef(uid).document()
            path = ref.path
            val safeProject = if (task.project in TASK_PROJECTS) task.project else "Pribadi"
            val safeRepeat = if (task.repeat in TASK_REPEATS) task.repeat else "none"
            val payload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "title" to cleanTitle,
                "notes" to task.notes.trim().take(2000),
                "dueDate" to task.dueDate.trim().take(20),
                "dueTime" to task.dueTime.trim().take(10),
                "priority" to task.priority.coerceIn(1, 4),
                "project" to safeProject,
                "completed" to task.completed,
                "reminderTime" to task.reminderTime.trim().take(10),
                "reminderReason" to task.reminderReason.trim().take(400),
                "reminderNotifiedDate" to task.reminderNotifiedDate.trim().take(20),
                "repeat" to safeRepeat,
                "subTasks" to task.subTasks.take(50).map { it.toMap() },
                "clientCreatedAt" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!task.completedAt.isNullOrBlank()) {
                payload["completedAt"] = task.completedAt.take(40)
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(task: TaskItem): Result<Unit> {
        var path = "users/unauthenticated/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "ID tugas tidak valid." }
            val cleanTitle = task.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Judul tugas tidak boleh kosong." }
            val ref = tasksColRef(uid).document(task.id)
            path = ref.path
            val safeProject = if (task.project in TASK_PROJECTS) task.project else "Pribadi"
            val safeRepeat = if (task.repeat in TASK_REPEATS) task.repeat else "none"
            val updates = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "notes" to task.notes.trim().take(2000),
                "dueDate" to task.dueDate.trim().take(20),
                "dueTime" to task.dueTime.trim().take(10),
                "priority" to task.priority.coerceIn(1, 4),
                "project" to safeProject,
                "completed" to task.completed,
                "completedAt" to task.completedAt?.take(40),
                "reminderTime" to task.reminderTime.trim().take(10),
                "reminderReason" to task.reminderReason.trim().take(400),
                "reminderNotifiedDate" to task.reminderNotifiedDate.trim().take(20),
                "repeat" to safeRepeat,
                "subTasks" to task.subTasks.take(50).map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(task: TaskItem): Result<Unit> {
        val nextDone = !task.completed
        return updateTask(
            task.copy(
                completed = nextDone,
                completedAt = if (nextDone) todayIso() else ""
            )
        )
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/unauthenticated/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "ID tugas tidak valid." }
            val ref = tasksColRef(uid).document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun batchApplyAutoReminders(suggestions: List<AutoReminderSuggestion>): Result<Int> {
        var path = "users/unauthenticated/tasks"
        return try {
            val uid = requireUserId()
            if (suggestions.isEmpty()) return Result.success(0)
            path = tasksColRef(uid).path
            val batch = db.batch()
            var count = 0
            suggestions.forEach { s ->
                if (s.taskId.isNotBlank() && s.reminderTime.isNotBlank()) {
                    val ref = tasksColRef(uid).document(s.taskId)
                    batch.update(
                        ref,
                        mapOf(
                            "reminderTime" to normalizeTime(s.reminderTime, "09:00"),
                            "reminderReason" to s.reminderReason.trim().take(400),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    count++
                }
            }
            batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addProgressPhoto(dateIso: String, note: String, imageBase64: String): Result<String> {
        var path = "users/unauthenticated/progressPhotos"
        return try {
            val uid = requireUserId()
            require(imageBase64.isNotBlank() && imageBase64.length <= 300_000) {
                "Ukuran foto terlalu besar setelah kompresi."
            }
            val ref = photosColRef(uid).document()
            path = ref.path
            val cleanDate = dateIso.trim().take(10).ifBlank { todayIso() }
            val payload = mapOf(
                "ownerId" to uid,
                "date" to cleanDate,
                "note" to note.trim().take(300),
                "imageBase64" to imageBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProgressPhoto(photoId: String): Result<Unit> {
        var path = "users/unauthenticated/progressPhotos/$photoId"
        return try {
            val uid = requireUserId()
            val ref = photosColRef(uid).document(photoId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri, maxDim: Int = 520, quality: Int = 65): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membaca gambar."))
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: return@withContext Result.failure(IllegalStateException("Format gambar tidak didukung."))
                val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else decoded

                var q = quality
                var b64: String
                do {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                    b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    q -= 10
                } while (b64.length > 260_000 && q >= 25)
                Result.success(b64)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun buildBackupJson(profile: UserProfile, tasks: List<TaskItem>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", todayIso())

        val locJson = JSONObject().apply {
            put("lat", profile.loc.lat)
            put("lng", profile.loc.lng)
            put("tz", profile.loc.tz)
            put("label", profile.loc.label)
        }
        val shJson = JSONObject().apply {
            put("P", JSONObject(profile.shiftHours.P.toMap()))
            put("S", JSONObject(profile.shiftHours.S.toMap()))
            put("M", JSONObject(profile.shiftHours.M.toMap()))
        }
        val paJson = JSONObject(profile.prayerAlerts.toMap())
        val shiftsJson = JSONObject()
        profile.shifts.forEach { (k, v) -> shiftsJson.put(k, v) }
        val partnersJson = JSONObject()
        profile.shiftPartners.forEach { (k, list) -> partnersJson.put(k, JSONArray(list)) }
        val workoutJson = JSONObject()
        profile.workoutDoneMap.forEach { (k, v) -> workoutJson.put(k, v) }

        root.put("loc", locJson)
        root.put("shiftHours", shJson)
        root.put("prayerAlerts", paJson)
        root.put("shifts", shiftsJson)
        root.put("shiftPartners", partnersJson)
        root.put("workoutDoneMap", workoutJson)
        root.put("widgets", JSONArray(profile.widgets))
        root.put("compactWidgets", profile.compactWidgets)

        val tasksArr = JSONArray()
        tasks.forEach { t ->
            val subArr = JSONArray()
            t.subTasks.forEach { st ->
                subArr.put(JSONObject(st.toMap()))
            }
            tasksArr.put(JSONObject().apply {
                put("title", t.title)
                put("notes", t.notes)
                put("dueDate", t.dueDate)
                put("dueTime", t.dueTime)
                put("priority", t.priority)
                put("project", t.project)
                put("completed", t.completed)
                if (!t.completedAt.isNullOrBlank()) put("completedAt", t.completedAt)
                put("reminderTime", t.reminderTime)
                put("reminderReason", t.reminderReason)
                put("reminderNotifiedDate", t.reminderNotifiedDate)
                put("repeat", t.repeat)
                put("subTasks", subArr)
            })
        }
        root.put("tasks", tasksArr)
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> {
        return try {
            val root = JSONObject(jsonText)
            val updates = mutableMapOf<String, Any>()

            root.optJSONObject("loc")?.let { loc ->
                updates["loc"] = LocationSetting(
                    lat = loc.optDouble("lat", -6.2088),
                    lng = loc.optDouble("lng", 106.8456),
                    tz = loc.optString("tz", "WIB"),
                    label = loc.optString("label", "Jakarta Pusat")
                ).toMap()
            }
            root.optJSONObject("shiftHours")?.let { sh ->
                fun parseRange(key: String, def: ShiftTimeRange): ShiftTimeRange {
                    val o = sh.optJSONObject(key) ?: return def
                    return ShiftTimeRange(
                        start = o.optString("start", def.start),
                        end = o.optString("end", def.end),
                        nextDay = o.optBoolean("nextDay", def.nextDay)
                    )
                }
                updates["shiftHours"] = ShiftHours(
                    P = parseRange("P", ShiftTimeRange("07:00", "14:00", false)),
                    S = parseRange("S", ShiftTimeRange("14:00", "21:00", false)),
                    M = parseRange("M", ShiftTimeRange("21:00", "07:00", true))
                ).toMap()
            }
            root.optJSONObject("prayerAlerts")?.let { pa ->
                updates["prayerAlerts"] = PrayerAlerts(
                    enabled = pa.optBoolean("enabled", true),
                    minutesBefore = pa.optInt("minutesBefore", 10),
                    subuh = pa.optBoolean("subuh", true),
                    dzuhur = pa.optBoolean("dzuhur", true),
                    ashar = pa.optBoolean("ashar", true),
                    maghrib = pa.optBoolean("maghrib", true),
                    isya = pa.optBoolean("isya", true)
                ).toMap()
            }
            root.optJSONObject("shifts")?.let { obj ->
                val map = mutableMapOf<String, String>()
                obj.keys().forEach { k -> map[k] = obj.optString(k) }
                updates["shifts"] = map.entries.take(400).associate { it.key to it.value }
            }
            root.optJSONObject("shiftPartners")?.let { obj ->
                val map = mutableMapOf<String, List<String>>()
                obj.keys().forEach { k ->
                    val arr = obj.optJSONArray(k)
                    if (arr != null) {
                        map[k] = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                    }
                }
                updates["shiftPartners"] = map.entries.take(400).associate { it.key to it.value }
            }
            root.optJSONObject("workoutDoneMap")?.let { obj ->
                val map = mutableMapOf<String, Boolean>()
                obj.keys().forEach { k -> map[k] = obj.optBoolean(k, false) }
                updates["workoutDoneMap"] = map.entries.take(400).associate { it.key to it.value }
            }
            root.optJSONArray("widgets")?.let { arr ->
                val list = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                if (list.isNotEmpty()) updates["widgets"] = list.take(10)
            }
            if (root.has("compactWidgets")) {
                updates["compactWidgets"] = root.optBoolean("compactWidgets", false)
            }

            if (updates.isNotEmpty()) {
                updateProfileFields(updates).getOrThrow()
            }

            var importedTasks = 0
            val tasksArr = root.optJSONArray("tasks")
            if (tasksArr != null) {
                for (i in 0 until minOf(tasksArr.length(), 100)) {
                    val o = tasksArr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    if (title.isEmpty()) continue
                    val subArr = o.optJSONArray("subTasks")
                    val subs = if (subArr != null) {
                        (0 until subArr.length()).mapNotNull { idx ->
                            val st = subArr.optJSONObject(idx) ?: return@mapNotNull null
                            SubTaskItem(
                                id = st.optString("id", UUID.randomUUID().toString().take(8)),
                                title = st.optString("title"),
                                completed = st.optBoolean("completed", false)
                            )
                        }
                    } else emptyList()
                    val task = TaskItem(
                        title = title,
                        notes = o.optString("notes"),
                        dueDate = o.optString("dueDate"),
                        dueTime = o.optString("dueTime"),
                        priority = o.optInt("priority", 2),
                        project = o.optString("project", "Pribadi"),
                        completed = o.optBoolean("completed", false),
                        completedAt = o.optString("completedAt").ifBlank { null },
                        reminderTime = o.optString("reminderTime"),
                        reminderReason = o.optString("reminderReason"),
                        reminderNotifiedDate = o.optString("reminderNotifiedDate"),
                        repeat = o.optString("repeat", "none"),
                        subTasks = subs
                    )
                    addTask(task).getOrThrow()
                    importedTasks++
                }
            }
            Result.success(importedTasks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
