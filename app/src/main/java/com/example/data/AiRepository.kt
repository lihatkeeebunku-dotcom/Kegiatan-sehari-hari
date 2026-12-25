package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiRepository {

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        promptText: String,
        image: Bitmap? = null
    ): String = runWithFallback(primary, fallback) { model ->
        val sb = StringBuilder()
        val flow = if (image != null) {
            model.generateContentStream(
                content {
                    image(image)
                    text(promptText)
                }
            )
        } else {
            model.generateContentStream(promptText)
        }
        flow.collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        sb.toString()
    }

    // 1. Smart Task Parser
    private val smartTaskSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Judul tugas ringkas berbahasa Indonesia"),
            "dueDate" to Schema.string("Tanggal format YYYY-MM-DD"),
            "dueTime" to Schema.string("Jam format HH:mm atau kosong"),
            "priority" to Schema.integer("1=kritis, 2=tinggi, 3=normal, 4=santai"),
            "project" to Schema.enumeration(TASK_PROJECTS, "Kategori proyek"),
            "repeat" to Schema.enumeration(TASK_REPEATS, "Pola pengulangan"),
            "reminderTime" to Schema.string("Saran jam pengingat HH:mm"),
            "reminderReason" to Schema.string("Alasan singkat ramah dalam bahasa Indonesia"),
            "notes" to Schema.string("Catatan opsional")
        )
    )

    private fun smartTaskModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = smartTaskSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val smartTaskPrimary by lazy { smartTaskModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val smartTaskFallback by lazy { smartTaskModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun parseSmartTask(
        rawInput: String,
        todayIso: String,
        shiftToday: ShiftCode,
        shiftRange: ShiftTimeRange?
    ): SmartTaskResult {
        val shiftInfo = if (shiftRange != null) {
            "${shiftToday.label} (${shiftRange.displayText()})"
        } else shiftToday.label
        val prompt = """
            Kamu adalah asisten perencana harian "Jaga Harian" berbahasa Indonesia yang ramah.
            Tanggal hari ini: $todayIso.
            Shift pengguna hari ini: $shiftInfo.
            Ubah kalimat tugas alami berikut menjadi tugas terstruktur. Pilih reminderTime yang tidak bentrok dengan jam shift.
            Input pengguna: "$rawInput"
        """.trimIndent()
        val jsonText = streamJson(smartTaskPrimary, smartTaskFallback, prompt)
        val json = JSONObject(jsonText)
        return SmartTaskResult(
            title = json.optString("title", rawInput.trim()).take(160),
            dueDate = json.optString("dueDate", todayIso).take(10),
            dueTime = json.optString("dueTime", ""),
            priority = json.optInt("priority", 2).coerceIn(1, 4),
            project = json.optString("project", "Pribadi").let { if (it in TASK_PROJECTS) it else "Pribadi" },
            repeat = json.optString("repeat", "none").let { if (it in TASK_REPEATS) it else "none" },
            reminderTime = normalizeTime(json.optString("reminderTime", "09:00"), "09:00"),
            reminderReason = json.optString("reminderReason", "Disesuaikan dengan jadwal shift hari ini."),
            notes = json.optString("notes", "")
        )
    }

    // 2. Auto Reminders Scheduler
    private val autoReminderSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "taskId" to Schema.string("ID tugas"),
                        "taskTitle" to Schema.string("Judul tugas"),
                        "reminderTime" to Schema.string("Jam pengingat baru HH:mm"),
                        "reminderReason" to Schema.string("Alasan singkat bebas bentrok shift & sholat")
                    )
                )
            )
        )
    )

    private fun autoReminderModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = autoReminderSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val autoReminderPrimary by lazy { autoReminderModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val autoReminderFallback by lazy { autoReminderModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun computeAutoReminders(
        tasks: List<TaskItem>,
        shiftToday: ShiftCode,
        shiftRange: ShiftTimeRange?,
        prayerEntries: List<PrayerEntry>,
        todayIso: String
    ): List<AutoReminderSuggestion> {
        val activeTasks = tasks.filter { !it.completed }.take(20)
        if (activeTasks.isEmpty()) return emptyList()

        val taskLines = activeTasks.joinToString("\n") { t ->
            "- id=${t.id} | title=${t.title} | prioritas=${t.priority} | dueDate=${t.dueDate} | dueTime=${t.dueTime} | proyek=${t.project}"
        }
        val prayerLines = prayerEntries.joinToString(", ") { "${it.name} ${it.timeText}" }
        val shiftDesc = if (shiftRange != null) "${shiftToday.label} (${shiftRange.displayText()})" else shiftToday.label

        val prompt = """
            Kamu adalah penjadwal pengingat pintar "Jaga Harian". Bahasa Indonesia ramah dan ringkas.
            Tanggal: $todayIso
            Shift hari ini: $shiftDesc
            Jadwal sholat Kemenag hari ini: $prayerLines
            Beri jeda minimal 20 menit dari jam sholat dan hindari jam sibuk shift pengguna.
            Jadwalkan ulang reminderTime (HH:mm) untuk setiap tugas berikut:
            $taskLines
        """.trimIndent()

        val jsonText = streamJson(autoReminderPrimary, autoReminderFallback, prompt)
        val arr = JSONObject(jsonText).optJSONArray("suggestions") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("taskId")
            if (id.isBlank()) return@mapNotNull null
            AutoReminderSuggestion(
                taskId = id,
                taskTitle = o.optString("taskTitle"),
                reminderTime = normalizeTime(o.optString("reminderTime", "09:00"), "09:00"),
                reminderReason = o.optString("reminderReason", "Bebas bentrok shift dan sholat.")
            )
        }
    }

    // 3. Multimodal Shift Table Scanner
    private val shiftScanSchema = Schema.obj(
        properties = mapOf(
            "rows" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Nama petugas/pegawai pada baris tabel"),
                        "days" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "day" to Schema.integer("Tanggal 1-31"),
                                    "code" to Schema.enumeration(listOf("P", "S", "M", "L", "-"), "Kode shift")
                                )
                            )
                        )
                    )
                )
            )
        )
    )

    private fun shiftScanModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = shiftScanSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val shiftScanPrimary by lazy { shiftScanModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val shiftScanFallback by lazy { shiftScanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun scanShiftTable(bitmap: Bitmap, yearMonthPrefix: String): List<ScannedShiftRow> {
        val prompt = """
            Baca foto tabel jadwal shift kerja ini dengan teliti.
            Ekstrak SEMUA baris nama orang beserta kode shift per tanggal (1 sampai 31).
            Normalisasi kode menjadi:
            - P (Pagi)
            - S (Siang / Sore)
            - M (Malam)
            - L (Libur / Off / Cuti)
            - - (kosong atau tidak terbaca)
            Bulan target: $yearMonthPrefix.
        """.trimIndent()
        val jsonText = streamJson(shiftScanPrimary, shiftScanFallback, prompt, bitmap)
        val rowsArr = JSONObject(jsonText).optJSONArray("rows") ?: JSONArray()
        return (0 until rowsArr.length()).mapNotNull { i ->
            val o = rowsArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isEmpty()) return@mapNotNull null
            val daysArr = o.optJSONArray("days") ?: JSONArray()
            val map = mutableMapOf<String, String>()
            for (d in 0 until daysArr.length()) {
                val item = daysArr.optJSONObject(d) ?: continue
                val day = item.optInt("day", 0)
                val code = item.optString("code", "-").uppercase()
                if (day in 1..31 && code in listOf("P", "S", "M", "L")) {
                    val dateIso = String.format("%s-%02d", yearMonthPrefix, day)
                    map[dateIso] = code
                }
            }
            ScannedShiftRow(name = name, entries = map)
        }
    }

    // 4. Streaming Workout AI Trainer Chat
    private fun trainerChatModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            maxOutputTokens = 2048
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                """
                Kamu adalah Pelatih Workout AI di aplikasi "Jaga Harian", khusus pekerja shift Indonesia.
                Gaya bahasa: Bahasa Indonesia ramah, suportif, ringkas, dan praktis.
                Selalu sesuaikan saran intensitas latihan dengan shift hari ini (ringan/mobilitas saat shift malam atau kurang tidur, moderat saat shift pagi/siang, optimal saat libur).
                KESELAMATAN UTAMA: Jika pengguna menyebut nyeri dada, sesak napas berat, pusing berputar/hampir pingsan, jantung berdebar ekstrem, atau cedera tajam, awali jawaban dengan peringatan tegas untuk segera berhenti latihan dan memeriksakan diri ke tenaga medis.
                """.trimIndent()
            )
        }
    )

    private val chatPrimary by lazy { trainerChatModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val chatFallback by lazy { trainerChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun sendTrainerChat(
        history: List<ChatMessage>,
        userMessage: String,
        shiftToday: ShiftCode,
        shiftRange: ShiftTimeRange?,
        onStreamChunk: (String) -> Unit
    ): String {
        val shiftDesc = if (shiftRange != null) "${shiftToday.label} (${shiftRange.displayText()})" else shiftToday.label
        val chatHistory = history.takeLast(12).map { msg ->
            content(role = msg.role) { text(msg.text) }
        }
        val contextualMessage = "[Konteks shift hari ini: $shiftDesc]\n$userMessage"
        return runWithFallback(chatPrimary, chatFallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(contextualMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 5. Structured Workout Plan Generator (bodyweight, safe, timed)
    private val workoutPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Judul sesi latihan"),
            "intensityLabel" to Schema.string("Label intensitas, misal Ringan / Moderat / Pemulihan"),
            "durationMinutes" to Schema.integer("Durasi total dalam menit"),
            "safetyNote" to Schema.string("Catatan keselamatan singkat"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Nama gerakan tanpa alat"),
                        "durationSeconds" to Schema.integer("Durasi gerakan dalam detik"),
                        "restSeconds" to Schema.integer("Durasi istirahat setelah gerakan dalam detik"),
                        "repsOrNote" to Schema.string("Panduan singkat repetisi atau teknik napas"),
                        "phase" to Schema.enumeration(listOf("Pemanasan", "Inti", "Pendinginan"), "Fase latihan")
                    )
                )
            )
        )
    )

    private fun workoutPlanModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = workoutPlanSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val planPrimary by lazy { workoutPlanModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val planFallback by lazy { workoutPlanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateWorkoutPlan(
        condition: String,
        durationMinutes: Int,
        shiftToday: ShiftCode,
        complaints: String
    ): WorkoutPlan {
        val prompt = """
            Buat rencana latihan AMAN TANPA ALAT (bodyweight) dalam bahasa Indonesia untuk pekerja shift.
            Shift hari ini: ${shiftToday.label}
            Kondisi energi: $condition
            Target durasi: $durationMinutes menit
            Keluhan/cedera terbaru: ${complaints.ifBlank { "Tidak ada" }}
            Wajib sertakan fase Pemanasan, Inti, dan Pendinginan lengkap dengan durasi detik dan istirahat.
        """.trimIndent()
        val jsonText = streamJson(planPrimary, planFallback, prompt)
        val json = JSONObject(jsonText)
        val arr = json.optJSONArray("exercises") ?: JSONArray()
        val exercises = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            WorkoutExercise(
                name = o.optString("name", "Gerakan Ringan"),
                durationSeconds = o.optInt("durationSeconds", 30).coerceIn(10, 300),
                restSeconds = o.optInt("restSeconds", 15).coerceIn(0, 120),
                repsOrNote = o.optString("repsOrNote", "Bernapas tenang"),
                phase = o.optString("phase", "Inti")
            )
        }
        return WorkoutPlan(
            title = json.optString("title", "Latihan Ramah Shift"),
            intensityLabel = json.optString("intensityLabel", "Ringan"),
            durationMinutes = json.optInt("durationMinutes", durationMinutes),
            safetyNote = json.optString("safetyNote", "Hentikan segera jika pusing, sesak napas, atau nyeri tajam."),
            exercises = exercises
        )
    }

    // 6. Auto Checklist from Trainer Chat
    private val checklistSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.string("Satu langkah praktis latihan atau pemulihan dalam bahasa Indonesia")
            )
        )
    )

    private fun checklistModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = checklistSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val checklistPrimary by lazy { checklistModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val checklistFallback by lazy { checklistModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateChecklistFromChat(
        history: List<ChatMessage>,
        shiftToday: ShiftCode
    ): List<WorkoutChecklistItem> {
        val transcript = history.takeLast(10).joinToString("\n") { "${it.role}: ${it.text}" }
        val prompt = """
            Dari ringkasan percakapan pelatih AI berikut (shift hari ini: ${shiftToday.label}), buat 5–8 poin ceklist latihan/pemulihan singkat berbahasa Indonesia yang mudah dicentang:
            $transcript
        """.trimIndent()
        val jsonText = streamJson(checklistPrimary, checklistFallback, prompt)
        val arr = JSONObject(jsonText).optJSONArray("items") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val text = arr.optString(i).trim()
            if (text.isEmpty()) null else WorkoutChecklistItem(text = text)
        }
    }
}
