package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.AutoReminderSuggestion
import com.example.data.ChatMessage
import com.example.data.FirestoreRepository
import com.example.data.LocationSetting
import com.example.data.PrayerAlerts
import com.example.data.PrayerSchedule
import com.example.data.PrayerTimeCalculator
import com.example.data.ProgressPhoto
import com.example.data.ScannedShiftRow
import com.example.data.ShiftCode
import com.example.data.ShiftHours
import com.example.data.SmartTaskResult
import com.example.data.TaskItem
import com.example.data.UserProfile
import com.example.data.WorkoutChecklistItem
import com.example.data.WorkoutPlan
import com.example.data.todayIso
import com.example.ui.components.ToastData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "JagaHarianVM"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class JagaHarianViewModel(
    private val firestoreRepo: FirestoreRepository,
    private val aiRepo: AiRepository = AiRepository()
) : ViewModel() {

    val profileState: StateFlow<DataUiState<UserProfile>> = firestoreRepo.observeUserProfile()
        .map<UserProfile?, DataUiState<UserProfile>> { profile ->
            DataUiState.Success(profile ?: UserProfile())
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(DataUiState.Error((fsErr ?: error).message ?: "Gagal memuat profil."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val tasksState: StateFlow<DataUiState<List<TaskItem>>> = firestoreRepo.observeTasks()
        .map<List<TaskItem>, DataUiState<List<TaskItem>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(DataUiState.Error((fsErr ?: error).message ?: "Gagal memuat tugas."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val photosState: StateFlow<DataUiState<List<ProgressPhoto>>> = firestoreRepo.observeProgressPhotos()
        .map<List<ProgressPhoto>, DataUiState<List<ProgressPhoto>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(DataUiState.Error((fsErr ?: error).message ?: "Gagal memuat foto progres."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    private val _toast = MutableStateFlow<ToastData?>(null)
    val toast: StateFlow<ToastData?> = _toast.asStateFlow()

    // AI States
    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _smartTaskPreview = MutableStateFlow<SmartTaskResult?>(null)
    val smartTaskPreview: StateFlow<SmartTaskResult?> = _smartTaskPreview.asStateFlow()

    private val _autoReminderPreview = MutableStateFlow<List<AutoReminderSuggestion>>(emptyList())
    val autoReminderPreview: StateFlow<List<AutoReminderSuggestion>> = _autoReminderPreview.asStateFlow()

    private val _scannedShiftRows = MutableStateFlow<List<ScannedShiftRow>>(emptyList())
    val scannedShiftRows: StateFlow<List<ScannedShiftRow>> = _scannedShiftRows.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                role = "model",
                text = "Halo! Saya Pelatih Workout AI kamu di Jaga Harian. Ceritakan kondisi tubuh atau keluhan hari ini agar saya sesuaikan latihan aman dengan jadwal shift kamu."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatStreamingText = MutableStateFlow<String?>(null)
    val chatStreamingText: StateFlow<String?> = _chatStreamingText.asStateFlow()

    private val _workoutPlan = MutableStateFlow<WorkoutPlan?>(null)
    val workoutPlan: StateFlow<WorkoutPlan?> = _workoutPlan.asStateFlow()

    private val _workoutChecklist = MutableStateFlow<List<WorkoutChecklistItem>>(emptyList())
    val workoutChecklist: StateFlow<List<WorkoutChecklistItem>> = _workoutChecklist.asStateFlow()

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile()
                .onFailure { e ->
                    showToast("Sinkronisasi awal gagal: ${e.localizedMessage}", isError = true)
                }
        }
    }

    fun showToast(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _toast.value = ToastData(message, isError)
            delay(3200L)
            if (_toast.value?.message == message) {
                _toast.value = null
            }
        }
    }

    fun clearAiError() { _aiError.value = null }
    fun clearSmartTaskPreview() { _smartTaskPreview.value = null }
    fun clearAutoReminderPreview() { _autoReminderPreview.value = emptyList() }
    fun clearScannedRows() { _scannedShiftRows.value = emptyList() }

    private fun currentProfile(): UserProfile =
        (profileState.value as? DataUiState.Success)?.data ?: UserProfile()

    private fun currentTasks(): List<TaskItem> =
        (tasksState.value as? DataUiState.Success)?.data ?: emptyList()

    fun prayerScheduleFor(loc: LocationSetting): PrayerSchedule =
        PrayerTimeCalculator.calculate(loc)

    // --- Profile & Settings Mutations ---
    fun setShiftForDate(dateIso: String, code: ShiftCode) {
        viewModelScope.launch {
            val map = currentProfile().shifts.toMutableMap()
            if (code == ShiftCode.NONE) map.remove(dateIso) else map[dateIso] = code.code
            firestoreRepo.updateProfileFields(mapOf("shifts" to map))
                .onSuccess { showToast("Shift tanggal $dateIso diperbarui.") }
                .onFailure { showToast("Gagal menyimpan shift.", isError = true) }
        }
    }

    fun setPartnersForDate(dateIso: String, partners: List<String>) {
        viewModelScope.launch {
            val clean = partners.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(12)
            val map = currentProfile().shiftPartners.toMutableMap()
            if (clean.isEmpty()) map.remove(dateIso) else map[dateIso] = clean
            firestoreRepo.updateProfileFields(mapOf("shiftPartners" to map))
                .onSuccess { showToast("Partner jaga disimpan.") }
                .onFailure { showToast("Gagal menyimpan partner jaga.", isError = true) }
        }
    }

    fun saveShiftHours(hours: ShiftHours) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(mapOf("shiftHours" to hours.toMap()))
                .onSuccess { showToast("Jam kerja shift diperbarui.") }
                .onFailure { showToast("Gagal menyimpan jam shift.", isError = true) }
        }
    }

    fun saveLocation(loc: LocationSetting) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(mapOf("loc" to loc.toMap()))
                .onSuccess { showToast("Lokasi jadwal sholat diperbarui ke ${loc.label}.") }
                .onFailure { showToast("Gagal menyimpan lokasi.", isError = true) }
        }
    }

    fun savePrayerAlerts(alerts: PrayerAlerts) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(mapOf("prayerAlerts" to alerts.toMap()))
                .onSuccess { showToast("Pengaturan pengingat sholat disimpan.") }
                .onFailure { showToast("Gagal menyimpan pengingat sholat.", isError = true) }
        }
    }

    fun toggleWorkoutDone(dateIso: String = todayIso()) {
        viewModelScope.launch {
            val map = currentProfile().workoutDoneMap.toMutableMap()
            val next = !(map[dateIso] == true)
            if (next) map[dateIso] = true else map.remove(dateIso)
            firestoreRepo.updateProfileFields(mapOf("workoutDoneMap" to map))
                .onSuccess {
                    showToast(if (next) "Mantap! Workout hari ini selesai." else "Status workout dibatalkan.")
                }
                .onFailure { showToast("Gagal memperbarui workout.", isError = true) }
        }
    }

    fun saveWidgetConfig(widgets: List<String>, compact: Boolean) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(
                mapOf("widgets" to widgets, "compactWidgets" to compact)
            )
                .onSuccess { showToast("Tampilan Beranda disimpan.") }
                .onFailure { showToast("Gagal menyimpan tampilan.", isError = true) }
        }
    }

    // --- Task CRUD ---
    fun addTask(task: TaskItem) {
        viewModelScope.launch {
            firestoreRepo.addTask(task)
                .onSuccess { showToast("Tugas ditambahkan.") }
                .onFailure { e -> showToast("Gagal menambah tugas: ${e.localizedMessage}", isError = true) }
        }
    }

    fun updateTask(task: TaskItem) {
        viewModelScope.launch {
            firestoreRepo.updateTask(task)
                .onSuccess { showToast("Tugas diperbarui.") }
                .onFailure { e -> showToast("Gagal memperbarui tugas: ${e.localizedMessage}", isError = true) }
        }
    }

    fun toggleTaskCompleted(task: TaskItem) {
        viewModelScope.launch {
            firestoreRepo.toggleTaskCompleted(task)
                .onFailure { showToast("Gagal mengubah status tugas.", isError = true) }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteTask(taskId)
                .onSuccess { showToast("Tugas dihapus.") }
                .onFailure { showToast("Gagal menghapus tugas.", isError = true) }
        }
    }

    // --- AI Actions ---
    fun parseSmartTask(rawText: String) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            _aiLoading.value = true
            _aiError.value = null
            try {
                val profile = currentProfile()
                val shiftToday = ShiftCode.fromCode(profile.shifts[todayIso()])
                val range = profile.shiftHours.rangeFor(shiftToday)
                val result = aiRepo.parseSmartTask(rawText, todayIso(), shiftToday, range)
                _smartTaskPreview.value = result
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart task timeout", e)
                _aiError.value = "Waktu pemrosesan AI habis. Coba lagi ya."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart task failed", e)
                _aiError.value = "AI gagal memproses tugas: ${e.localizedMessage ?: "Periksa koneksi atau App Check."}"
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun runAutoReminders() {
        viewModelScope.launch {
            val active = currentTasks().filter { !it.completed }
            if (active.isEmpty()) {
                showToast("Belum ada tugas aktif untuk dijadwalkan.")
                return@launch
            }
            _aiLoading.value = true
            _aiError.value = null
            try {
                val profile = currentProfile()
                val shiftToday = ShiftCode.fromCode(profile.shifts[todayIso()])
                val range = profile.shiftHours.rangeFor(shiftToday)
                val prayers = PrayerTimeCalculator.calculate(profile.loc).entries
                val suggestions = aiRepo.computeAutoReminders(active, shiftToday, range, prayers, todayIso())
                _autoReminderPreview.value = suggestions
                if (suggestions.isEmpty()) {
                    showToast("AI tidak menemukan perubahan jadwal pengingat.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto reminders timeout", e)
                _aiError.value = "Permintaan AI kehabisan waktu. Silakan coba lagi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto reminders failed", e)
                _aiError.value = "Gagal menjadwalkan pengingat AI: ${e.localizedMessage}"
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun applyAutoReminders() {
        val list = _autoReminderPreview.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            firestoreRepo.batchApplyAutoReminders(list)
                .onSuccess { count ->
                    _autoReminderPreview.value = emptyList()
                    showToast("$count pengingat tugas berhasil diperbarui!")
                }
                .onFailure { showToast("Gagal menerapkan pengingat.", isError = true) }
        }
    }

    fun scanShiftPhoto(context: Context, uri: Uri, yearMonthPrefix: String) {
        viewModelScope.launch {
            _aiLoading.value = true
            _aiError.value = null
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(context, uri, 1280)
                } ?: throw IllegalStateException("Gagal membaca gambar jadwal.")
                val rows = aiRepo.scanShiftTable(bitmap, yearMonthPrefix)
                _scannedShiftRows.value = rows
                if (rows.isEmpty()) {
                    showToast("Tidak ada baris jadwal yang terbaca. Coba foto lebih jelas.", isError = true)
                } else {
                    showToast("Terbaca ${rows.size} baris nama. Pilih namamu untuk menyimpan.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Scan shift timeout", e)
                _aiError.value = "Pemindaian foto terlalu lama. Coba gunakan foto yang lebih terang & fokus."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scan shift failed", e)
                _aiError.value = "Gagal memindai jadwal: ${e.localizedMessage}"
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun applyScannedShiftRow(selectedRow: ScannedShiftRow, allRows: List<ScannedShiftRow>) {
        viewModelScope.launch {
            val profile = currentProfile()
            val shiftsMap = profile.shifts.toMutableMap()
            val partnersMap = profile.shiftPartners.toMutableMap()

            selectedRow.entries.forEach { (dateIso, code) ->
                shiftsMap[dateIso] = code
                val sameShiftPartners = allRows
                    .filter { it.name != selectedRow.name && it.entries[dateIso] == code && code in listOf("P", "S", "M") }
                    .map { it.name }
                    .take(12)
                if (sameShiftPartners.isNotEmpty()) {
                    partnersMap[dateIso] = sameShiftPartners
                }
            }

            firestoreRepo.updateProfileFields(
                mapOf("shifts" to shiftsMap, "shiftPartners" to partnersMap)
            )
                .onSuccess {
                    _scannedShiftRows.value = emptyList()
                    showToast("Jadwal & partner jaga untuk ${selectedRow.name} tersimpan!")
                }
                .onFailure { showToast("Gagal menyimpan hasil pindai.", isError = true) }
        }
    }

    fun sendTrainerMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val warningKeywords = listOf("nyeri dada", "sesak", "pingsan", "pusing berat", "berdebar", "muntah")
        val userMsg = ChatMessage(role = "user", text = clean)
        val historyBefore = _chatMessages.value
        _chatMessages.value = historyBefore + userMsg
        _chatStreamingText.value = ""
        _aiError.value = null

        viewModelScope.launch {
            try {
                val profile = currentProfile()
                val shiftToday = ShiftCode.fromCode(profile.shifts[todayIso()])
                val range = profile.shiftHours.rangeFor(shiftToday)
                val fullReply = aiRepo.sendTrainerChat(
                    history = historyBefore,
                    userMessage = clean,
                    shiftToday = shiftToday,
                    shiftRange = range,
                    onStreamChunk = { partial -> _chatStreamingText.value = partial }
                )
                val isWarning = warningKeywords.any { it in clean.lowercase() } ||
                    "segera berhenti" in fullReply.lowercase() || "tenaga medis" in fullReply.lowercase()
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    role = "model",
                    text = fullReply.ifBlank { "Maaf, saya belum bisa merespons saat ini." },
                    isWarning = isWarning
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Trainer chat timeout", e)
                _aiError.value = "Balasan Pelatih AI habis waktu. Coba kirim ulang."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Trainer chat failed", e)
                _aiError.value = "Gagal menghubungi Pelatih AI: ${e.localizedMessage}"
            } finally {
                _chatStreamingText.value = null
            }
        }
    }

    fun generateWorkoutPlan(condition: String, durationMinutes: Int, complaints: String) {
        viewModelScope.launch {
            _aiLoading.value = true
            _aiError.value = null
            try {
                val shiftToday = ShiftCode.fromCode(currentProfile().shifts[todayIso()])
                val plan = aiRepo.generateWorkoutPlan(condition, durationMinutes, shiftToday, complaints)
                _workoutPlan.value = plan
                showToast("Rencana latihan aman siap dijalankan!")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Workout plan timeout", e)
                _aiError.value = "Pembuatan rencana latihan terlalu lama. Coba lagi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Workout plan failed", e)
                _aiError.value = "Gagal membuat rencana latihan: ${e.localizedMessage}"
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun generateChecklistFromChat() {
        viewModelScope.launch {
            _aiLoading.value = true
            _aiError.value = null
            try {
                val shiftToday = ShiftCode.fromCode(currentProfile().shifts[todayIso()])
                val items = aiRepo.generateChecklistFromChat(_chatMessages.value, shiftToday)
                _workoutChecklist.value = items
                if (items.isNotEmpty()) showToast("Ceklist latihan dibuat dari obrolan!")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Checklist timeout", e)
                _aiError.value = "Pembuatan ceklist habis waktu. Coba lagi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Checklist failed", e)
                _aiError.value = "Gagal membuat ceklist: ${e.localizedMessage}"
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun toggleChecklistItem(id: String) {
        _workoutChecklist.value = _workoutChecklist.value.map {
            if (it.id == id) it.copy(checked = !it.checked) else it
        }
    }

    // --- Progress Photos ---
    fun uploadProgressPhoto(context: Context, uri: Uri, dateIso: String, note: String) {
        viewModelScope.launch {
            firestoreRepo.compressUriToBase64(context, uri)
                .onSuccess { b64 ->
                    firestoreRepo.addProgressPhoto(dateIso, note, b64)
                        .onSuccess { showToast("Foto progres berhasil disimpan.") }
                        .onFailure { e -> showToast("Gagal menyimpan foto: ${e.localizedMessage}", isError = true) }
                }
                .onFailure { e -> showToast("Gagal mengolah foto: ${e.localizedMessage}", isError = true) }
        }
    }

    fun deleteProgressPhoto(photoId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteProgressPhoto(photoId)
                .onSuccess { showToast("Foto progres dihapus.") }
                .onFailure { showToast("Gagal menghapus foto.", isError = true) }
        }
    }

    // --- Backup JSON ---
    fun buildBackupJson(): String = firestoreRepo.buildBackupJson(currentProfile(), currentTasks())

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            firestoreRepo.importBackupJson(jsonText)
                .onSuccess { count -> showToast("Backup berhasil diimpor ($count tugas baru).") }
                .onFailure { e -> showToast("Format backup tidak valid: ${e.localizedMessage}", isError = true) }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height, 1f)
        return if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * ratio).toInt().coerceAtLeast(1),
                (bmp.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bmp
    }
}
