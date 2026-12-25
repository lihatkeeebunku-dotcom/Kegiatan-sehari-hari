package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.INDONESIA_CITY_PRESETS
import com.example.data.LocationSetting
import com.example.data.NotificationHelper
import com.example.data.PrayerAlerts
import com.example.data.PrayerSchedule
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.PrayerArcGauge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle

@Composable
fun PrayerScreen(
    profile: UserProfile,
    schedule: PrayerSchedule,
    onSaveLocation: (LocationSetting) -> Unit,
    onSaveAlerts: (PrayerAlerts) -> Unit,
    onNotifyToast: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    val context = LocalContext.current

    var labelInput by remember(profile.loc.label) { mutableStateOf(profile.loc.label) }
    var latInput by remember(profile.loc.lat) { mutableStateOf(profile.loc.lat.toString()) }
    var lngInput by remember(profile.loc.lng) { mutableStateOf(profile.loc.lng.toString()) }
    var tzInput by remember(profile.loc.tz) { mutableStateOf(profile.loc.tz) }

    var alertsEnabled by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.enabled) }
    var minBefore by remember(profile.prayerAlerts) { mutableIntStateOf(profile.prayerAlerts.minutesBefore) }
    var subuhOn by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.subuh) }
    var dzuhurOn by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.dzuhur) }
    var asharOn by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.ashar) }
    var maghribOn by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.maghrib) }
    var isyaOn by remember(profile.prayerAlerts) { mutableStateOf(profile.prayerAlerts.isya) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showReminder(
                context,
                101,
                "Pengingat Sholat Aktif",
                "Kamu akan diingatkan $minBefore menit sebelum ${schedule.nextPrayer.name} (${schedule.nextPrayer.timeText})."
            )
            onNotifyToast("Izin notifikasi diberikan.")
        } else {
            onNotifyToast("Izin notifikasi ditolak; gunakan pengingat dalam aplikasi.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Jadwal Sholat Kemenag",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
        }

        // Timetable Card with Arc
        item {
            GlassCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.loc.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "${profile.loc.tz} · Kemenag RI",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentPrimary
                    )
                }
                PrayerArcGauge(
                    progress = schedule.progressFraction,
                    nextName = schedule.nextPrayer.name,
                    nextTime = schedule.nextPrayer.timeText,
                    countdown = schedule.countdownText
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    schedule.entries.forEach { entry ->
                        val isNext = entry.key == schedule.nextPrayer.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isNext) glass.accentPrimary.copy(alpha = 0.16f)
                                    else glass.glassSurface.copy(alpha = 0.4f)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isNext) glass.accentPrimary else glass.textPrimary
                            )
                            Text(
                                text = "${entry.timeText} ${profile.loc.tz}",
                                style = MonoNumberStyle.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isNext) glass.accentPrimary else glass.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Manual Coordinate & Timezone Settings (NO GPS, NO Maps)
        item {
            GlassCard(padding = 18.dp) {
                Text("Koordinat & Zona Waktu (Manual)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    INDONESIA_CITY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = labelInput == preset.label,
                            onClick = {
                                labelInput = preset.label
                                latInput = preset.lat.toString()
                                lngInput = preset.lng.toString()
                                tzInput = preset.tz
                                onSaveLocation(preset)
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("Label Kota") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latInput,
                        onValueChange = { latInput = it },
                        label = { Text("Lintang (Lat)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngInput,
                        onValueChange = { lngInput = it },
                        label = { Text("Bujur (Lng)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WIB", "WITA", "WIT").forEach { z ->
                        FilterChip(
                            selected = tzInput == z,
                            onClick = { tzInput = z },
                            label = { Text(z) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val lat = latInput.replace(",", ".").toDoubleOrNull() ?: -6.2088
                        val lng = lngInput.replace(",", ".").toDoubleOrNull() ?: 106.8456
                        onSaveLocation(LocationSetting(lat, lng, tzInput, labelInput.ifBlank { "Kota Pilihan" }))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_location_button")
                ) {
                    Text("Simpan Koordinat & Hitung Ulang")
                }
            }
        }

        // Notification Alert Settings
        item {
            GlassCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pengingat Sholat", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Switch(
                        checked = alertsEnabled,
                        onCheckedChange = { enabled ->
                            alertsEnabled = enabled
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
                Text("Ingatkan beberapa menit sebelumnya:", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { m ->
                        FilterChip(
                            selected = minBefore == m,
                            onClick = { minBefore = m },
                            label = { Text(if (m == 0) "Tepat waktu" else "$m mnt") }
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = glass.glassDivider)
                PrayerToggleRow("Subuh", subuhOn) { subuhOn = it }
                PrayerToggleRow("Dzuhur", dzuhurOn) { dzuhurOn = it }
                PrayerToggleRow("Ashar", asharOn) { asharOn = it }
                PrayerToggleRow("Maghrib", maghribOn) { maghribOn = it }
                PrayerToggleRow("Isya", isyaOn) { isyaOn = it }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                NotificationHelper.showReminder(
                                    context,
                                    101,
                                    "Tes Pengingat Sholat",
                                    "Berikutnya: ${schedule.nextPrayer.name} pukul ${schedule.nextPrayer.timeText} ${profile.loc.tz}."
                                )
                                onNotifyToast("Notifikasi uji coba dikirim.")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes")
                    }
                    Button(
                        onClick = {
                            onSaveAlerts(
                                PrayerAlerts(
                                    enabled = alertsEnabled,
                                    minutesBefore = minBefore,
                                    subuh = subuhOn,
                                    dzuhur = dzuhurOn,
                                    ashar = asharOn,
                                    maghrib = maghribOn,
                                    isya = isyaOn
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.6f).testTag("save_prayer_alerts_button")
                    ) {
                        Text("Simpan Pengingat")
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
