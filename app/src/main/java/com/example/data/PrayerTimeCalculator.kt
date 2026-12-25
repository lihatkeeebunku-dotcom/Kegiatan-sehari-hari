package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class PrayerEntry(
    val key: String,
    val name: String,
    val timeText: String,
    val minutesOfDay: Int
)

data class PrayerSchedule(
    val entries: List<PrayerEntry>,
    val nextPrayer: PrayerEntry,
    val previousPrayer: PrayerEntry,
    val progressFraction: Float,
    val countdownText: String
)

object PrayerTimeCalculator {
    // Kemenag RI parameters: Subuh 20°, Isya 18°, Ashar Shafi'i (1), Ihtiyat +2 menit
    private const val FAJR_ANGLE = 20.0
    private const val ISHA_ANGLE = 18.0
    private const val IHTIYAT_MINUTES = 2.0 / 60.0

    fun calculate(loc: LocationSetting, calendar: Calendar = Calendar.getInstance()): PrayerSchedule {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val tz = loc.utcOffsetHours().toDouble()

        val jd = julianDate(year, month, day) - loc.lng / (15.0 * 24.0)
        val (decl, eqTime) = sunPosition(jd)

        val noon = fixHour(12.0 + tz - loc.lng / 15.0 - eqTime)
        val subuh = noon - hourAngle(loc.lat, decl, -FAJR_ANGLE)
        val terbit = noon - hourAngle(loc.lat, decl, -0.833)
        val dzuhur = noon + IHTIYAT_MINUTES
        val ashar = noon + asrHourAngle(loc.lat, decl, 1.0) + IHTIYAT_MINUTES
        val maghrib = noon + hourAngle(loc.lat, decl, -0.833) + IHTIYAT_MINUTES
        val isya = noon + hourAngle(loc.lat, decl, -ISHA_ANGLE) + IHTIYAT_MINUTES

        val entries = listOf(
            buildEntry("subuh", "Subuh", subuh),
            buildEntry("dzuhur", "Dzuhur", dzuhur),
            buildEntry("ashar", "Ashar", ashar),
            buildEntry("maghrib", "Maghrib", maghrib),
            buildEntry("isya", "Isya", isya)
        )

        val nowMin = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val nextIdx = entries.indexOfFirst { it.minutesOfDay > nowMin }

        val (prev, next, progress, remainingMin) = if (nextIdx == -1) {
            val prevP = entries.last()
            val nextP = entries.first()
            val span = (24 * 60 - prevP.minutesOfDay) + nextP.minutesOfDay
            val elapsed = nowMin - prevP.minutesOfDay
            Quad(prevP, nextP, (elapsed.toFloat() / span.coerceAtLeast(1)).coerceIn(0f, 1f), span - elapsed)
        } else if (nextIdx == 0) {
            val prevP = entries.last()
            val nextP = entries.first()
            val span = (24 * 60 - prevP.minutesOfDay) + nextP.minutesOfDay
            val elapsed = (24 * 60 - prevP.minutesOfDay) + nowMin
            Quad(prevP, nextP, (elapsed.toFloat() / span.coerceAtLeast(1)).coerceIn(0f, 1f), nextP.minutesOfDay - nowMin)
        } else {
            val prevP = entries[nextIdx - 1]
            val nextP = entries[nextIdx]
            val span = nextP.minutesOfDay - prevP.minutesOfDay
            val elapsed = nowMin - prevP.minutesOfDay
            Quad(prevP, nextP, (elapsed.toFloat() / span.coerceAtLeast(1)).coerceIn(0f, 1f), nextP.minutesOfDay - nowMin)
        }

        val hours = remainingMin / 60
        val mins = remainingMin % 60
        val countdown = if (hours > 0) "${hours}j ${mins}m lagi" else "${mins} menit lagi"

        // Day arc progress from Subuh to Isya (for centerpiece visual)
        val sunriseMin = toMinutes(terbit)
        val _unused = sunriseMin
        return PrayerSchedule(
            entries = entries,
            nextPrayer = next,
            previousPrayer = prev,
            progressFraction = progress,
            countdownText = countdown
        )
    }

    private data class Quad(
        val prev: PrayerEntry,
        val next: PrayerEntry,
        val progress: Float,
        val remainingMin: Int
    )

    private fun buildEntry(key: String, name: String, rawHours: Double): PrayerEntry {
        val min = toMinutes(rawHours)
        val h = min / 60
        val m = min % 60
        return PrayerEntry(
            key = key,
            name = name,
            timeText = String.format(Locale.US, "%02d:%02d", h, m),
            minutesOfDay = min
        )
    }

    private fun toMinutes(rawHours: Double): Int {
        val fixed = fixHour(rawHours)
        return (Math.round(fixed * 60.0).toInt()) % (24 * 60)
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(degToRad(g)) + 0.020 * sin(degToRad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = radToDeg(atan2(cos(degToRad(e)) * sin(degToRad(l)), cos(degToRad(l)))) / 15.0
        val eqTime = q / 15.0 - fixHour(ra)
        val decl = radToDeg(asin(sin(degToRad(e)) * sin(degToRad(l))))
        return decl to eqTime
    }

    private fun hourAngle(lat: Double, decl: Double, alt: Double): Double {
        val cosH = (sin(degToRad(alt)) - sin(degToRad(lat)) * sin(degToRad(decl))) /
            (cos(degToRad(lat)) * cos(degToRad(decl)))
        return radToDeg(acos(cosH.coerceIn(-1.0, 1.0))) / 15.0
    }

    private fun asrHourAngle(lat: Double, decl: Double, shadowFactor: Double): Double {
        val angle = radToDeg(atan(1.0 / (shadowFactor + tan(degToRad(kotlin.math.abs(lat - decl))))))
        return hourAngle(lat, decl, angle)
    }

    private fun degToRad(d: Double): Double = d * PI / 180.0
    private fun radToDeg(r: Double): Double = r * 180.0 / PI
    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double): Double = h - 24.0 * floor(h / 24.0)
}
