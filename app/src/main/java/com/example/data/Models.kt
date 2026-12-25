package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ShiftCode(val code: String, val label: String, val shortLabel: String) {
    P("P", "Shift Pagi", "Pagi"),
    S("S", "Shift Siang", "Siang"),
    M("M", "Shift Malam", "Malam"),
    L("L", "Libur", "Libur"),
    NONE("", "Belum Diatur", "-");

    companion object {
        fun fromCode(raw: String?): ShiftCode =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

val TASK_PROJECTS = listOf("Pribadi", "Kerja", "Rumah", "Kesehatan", "Belanja")
val TASK_REPEATS = listOf("none", "daily", "weekly")
val DEFAULT_WIDGET_ORDER = listOf("shift", "ai_reminder", "prayer", "tasks", "workout")

object WidgetLabels {
    fun labelFor(id: String): String = when (id) {
        "shift" -> "Hero Shift Hari Ini"
        "ai_reminder" -> "Pengingat Otomatis AI"
        "prayer" -> "Jadwal Sholat Kemenag"
        "tasks" -> "Tugas Fokus"
        "workout" -> "Workout & Streak"
        else -> id
    }
}

@Keep
@IgnoreExtraProperties
data class ShiftTimeRange(
    val start: String = "07:00",
    val end: String = "14:00",
    val nextDay: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "start" to normalizeTime(start, "07:00"),
        "end" to normalizeTime(end, "14:00"),
        "nextDay" to nextDay
    )

    fun displayText(): String = if (nextDay) "$start – $end (+1)" else "$start – $end"
}

@Keep
@IgnoreExtraProperties
data class ShiftHours(
    val P: ShiftTimeRange = ShiftTimeRange("07:00", "14:00", false),
    val S: ShiftTimeRange = ShiftTimeRange("14:00", "21:00", false),
    val M: ShiftTimeRange = ShiftTimeRange("21:00", "07:00", true)
) {
    fun rangeFor(code: ShiftCode): ShiftTimeRange? = when (code) {
        ShiftCode.P -> P
        ShiftCode.S -> S
        ShiftCode.M -> M
        else -> null
    }

    fun toMap(): Map<String, Any> = mapOf(
        "P" to P.toMap(),
        "S" to S.toMap(),
        "M" to M.toMap()
    )
}

@Keep
@IgnoreExtraProperties
data class LocationSetting(
    val lat: Double = -6.2088,
    val lng: Double = 106.8456,
    val tz: String = "WIB",
    val label: String = "Jakarta Pusat"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "lat" to lat.coerceIn(-90.0, 90.0),
        "lng" to lng.coerceIn(-180.0, 180.0),
        "tz" to if (tz in listOf("WIB", "WITA", "WIT")) tz else "WIB",
        "label" to label.trim().ifBlank { "Jakarta Pusat" }.take(80)
    )

    fun utcOffsetHours(): Int = when (tz) {
        "WITA" -> 8
        "WIT" -> 9
        else -> 7
    }
}

val INDONESIA_CITY_PRESETS = listOf(
    LocationSetting(-6.2088, 106.8456, "WIB", "Jakarta Pusat"),
    LocationSetting(-6.9175, 107.6191, "WIB", "Bandung"),
    LocationSetting(-7.2575, 112.7521, "WIB", "Surabaya"),
    LocationSetting(-7.7956, 110.3695, "WIB", "Yogyakarta"),
    LocationSetting(3.5952, 98.6722, "WIB", "Medan"),
    LocationSetting(-8.6705, 115.2126, "WITA", "Denpasar"),
    LocationSetting(-5.1477, 119.4327, "WITA", "Makassar"),
    LocationSetting(-1.2379, 116.8529, "WITA", "Balikpapan"),
    LocationSetting(-3.6954, 128.1814, "WIT", "Ambon"),
    LocationSetting(-2.5916, 140.6690, "WIT", "Jayapura")
)

@Keep
@IgnoreExtraProperties
data class PrayerAlerts(
    val enabled: Boolean = true,
    val minutesBefore: Int = 10,
    val subuh: Boolean = true,
    val dzuhur: Boolean = true,
    val ashar: Boolean = true,
    val maghrib: Boolean = true,
    val isya: Boolean = true
) {
    fun toMap(): Map<String, Any> = mapOf(
        "enabled" to enabled,
        "minutesBefore" to minutesBefore.coerceIn(0, 60),
        "subuh" to subuh,
        "dzuhur" to dzuhur,
        "ashar" to ashar,
        "maghrib" to maghrib,
        "isya" to isya
    )
}

@Keep
@IgnoreExtraProperties
data class SubTaskItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String = "",
    val completed: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { UUID.randomUUID().toString().take(8) },
        "title" to title.trim().take(120),
        "completed" to completed
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val ownerId: String = "",
    val loc: LocationSetting = LocationSetting(),
    val shiftHours: ShiftHours = ShiftHours(),
    val prayerAlerts: PrayerAlerts = PrayerAlerts(),
    val shifts: Map<String, String> = emptyMap(),
    val shiftPartners: Map<String, List<String>> = emptyMap(),
    val workoutDoneMap: Map<String, Boolean> = emptyMap(),
    val widgets: List<String> = DEFAULT_WIDGET_ORDER,
    val compactWidgets: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val notes: String = "",
    val dueDate: String = "",
    val dueTime: String = "",
    val priority: Int = 2,
    val project: String = "Pribadi",
    val completed: Boolean = false,
    val completedAt: String? = null,
    val reminderTime: String = "",
    val reminderReason: String = "",
    val reminderNotifiedDate: String = "",
    val repeat: String = "none",
    val subTasks: List<SubTaskItem> = emptyList(),
    val clientCreatedAt: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProgressPhoto(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val date: String = todayIso(),
    val note: String = "",
    val imageBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SmartTaskResult(
    val title: String,
    val dueDate: String,
    val dueTime: String,
    val priority: Int,
    val project: String,
    val repeat: String,
    val reminderTime: String,
    val reminderReason: String,
    val notes: String = ""
)

data class AutoReminderSuggestion(
    val taskId: String,
    val taskTitle: String,
    val reminderTime: String,
    val reminderReason: String
)

data class ScannedShiftRow(
    val name: String,
    val entries: Map<String, String>
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString().take(8),
    val role: String, // "user" or "model"
    val text: String,
    val isWarning: Boolean = false
)

data class WorkoutExercise(
    val name: String,
    val durationSeconds: Int,
    val restSeconds: Int,
    val repsOrNote: String,
    val phase: String // "Pemanasan", "Inti", "Pendinginan"
)

data class WorkoutPlan(
    val title: String,
    val intensityLabel: String,
    val durationMinutes: Int,
    val safetyNote: String,
    val exercises: List<WorkoutExercise>
)

data class WorkoutChecklistItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val text: String,
    val checked: Boolean = false
)

fun normalizeTime(raw: String, fallback: String): String {
    val clean = raw.trim().replace(".", ":")
    val match = Regex("^(\\d{1,2}):(\\d{1,2})$").find(clean) ?: return fallback
    val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return fallback
    val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return fallback
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun todayIso(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun tomorrowIso(): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, 1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun isoOffsetDays(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun formatIndonesianDate(isoDate: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = parser.parse(isoDate) ?: return isoDate
        SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID")).format(date)
    } catch (_: Exception) {
        isoDate
    }
}

fun formatShortDayLabel(isoDate: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = parser.parse(isoDate) ?: return isoDate.takeLast(2)
        SimpleDateFormat("d", Locale("id", "ID")).format(date)
    } catch (_: Exception) {
        isoDate.takeLast(2)
    }
}

fun partnerInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale("id", "ID"))
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale("id", "ID"))
    }
}

fun computeWorkoutStreak(doneMap: Map<String, Boolean>): Int {
    var streak = 0
    val cal = Calendar.getInstance()
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val todayKey = fmt.format(cal.time)
    if (doneMap[todayKey] != true) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (streak < 365) {
        val key = fmt.format(cal.time)
        if (doneMap[key] == true) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        } else {
            break
        }
    }
    return streak
}
