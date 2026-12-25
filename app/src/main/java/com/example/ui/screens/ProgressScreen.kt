package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ProgressPhoto
import com.example.data.ShiftCode
import com.example.data.TaskItem
import com.example.data.UserProfile
import com.example.data.computeWorkoutStreak
import com.example.data.formatShortDayLabel
import com.example.data.isoOffsetDays
import com.example.data.todayIso
import com.example.ui.components.CapsuleStreakChart
import com.example.ui.components.CustomConfirmDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.ProgressRing
import com.example.ui.components.ShiftBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle

@Composable
fun ProgressScreen(
    userEmail: String,
    profile: UserProfile,
    tasks: List<TaskItem>,
    photos: List<ProgressPhoto>,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onUploadPhoto: (android.net.Uri, String, String) -> Unit,
    onDeletePhoto: (String) -> Unit,
    onBuildBackupJson: () -> String,
    onImportBackupJson: (String) -> Unit,
    onSignOut: () -> Unit,
    onNotifyToast: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    val context = LocalContext.current

    var photoDate by remember { mutableStateOf(todayIso()) }
    var photoNote by remember { mutableStateOf("") }
    var pendingPhotoDelete by remember { mutableStateOf<ProgressPhoto?>(null) }
    var previewPhoto by remember { mutableStateOf<ProgressPhoto?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val completedTasks = remember(tasks) { tasks.count { it.completed } }
    val taskRate = if (tasks.isEmpty()) 0f else completedTasks.toFloat() / tasks.size.toFloat()
    val streak = remember(profile.workoutDoneMap) { computeWorkoutStreak(profile.workoutDoneMap) }
    val last10Days = remember(profile.workoutDoneMap) {
        (9 downTo 0).map { offset ->
            val iso = isoOffsetDays(offset)
            formatShortDayLabel(iso) to (profile.workoutDoneMap[iso] == true)
        }
    }
    val shiftCounts = remember(profile.shifts) {
        profile.shifts.values.groupingBy { ShiftCode.fromCode(it) }.eachCount()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPhoto(uri, photoDate.ifBlank { todayIso() }, photoNote)
            photoNote = ""
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                onNotifyToast("Backup JSON berhasil diekspor!")
            } catch (e: Exception) {
                onNotifyToast("Gagal mengekspor: ${e.localizedMessage}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    pendingImportJson = content
                }
            } catch (e: Exception) {
                onNotifyToast("Gagal membaca file backup.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Progres & Backup Data",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
        }

        // Summary Stats
        item {
            GlassCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ringkasan Tugas", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(
                            "$completedTasks selesai dari ${tasks.size} total tugas",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Streak Workout: $streak hari", style = MaterialTheme.typography.titleSmall, color = glass.accentSecondary)
                    }
                    ProgressRing(progress = taskRate, centerText = "${(taskRate * 100).toInt()}%", sizeDp = 82.dp)
                }
                Spacer(Modifier.height(14.dp))
                CapsuleStreakChart(days = last10Days)
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(ShiftCode.P, ShiftCode.S, ShiftCode.M, ShiftCode.L).forEach { sc ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ShiftBadge(sc)
                            Text(
                                text = "${shiftCounts[sc] ?: 0} hari",
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Progress Photos Card
        item {
            GlassCard(padding = 18.dp) {
                Text("Foto Progres Bertanggal", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = photoDate,
                        onValueChange = { photoDate = it },
                        label = { Text("Tanggal") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = photoNote,
                        onValueChange = { photoNote = it },
                        label = { Text("Catatan") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("add_progress_photo_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Foto Progres")
                }

                if (photos.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Belum ada foto progres. Simpan dokumentasi perubahan kebugaranmu dengan aman di cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                    photos.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { photo ->
                                val bmp = remember(photo.imageBase64) { decodeBase64(photo.imageBase64) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(glass.glassSurface)
                                        .clickable { previewPhoto = photo }
                                ) {
                                    Column {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = photo.note.ifBlank { "Foto progres ${photo.date}" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(photo.date, style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                                if (photo.note.isNotBlank()) {
                                                    Text(photo.note, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                }
                                            }
                                            IconButton(onClick = { pendingPhotoDelete = photo }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Hapus foto",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        // Backup JSON Card
        item {
            GlassCard(padding = 18.dp) {
                Text("Backup & Pulihkan Data (JSON)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ekspor seluruh jadwal shift, partner jaga, tugas, dan pengaturan ke file JSON lokal atau impor kembali kapan saja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportLauncher.launch("jaga-harian-backup-${todayIso()}.json") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("export_backup_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ekspor")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("import_backup_button")
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Impor")
                    }
                }
            }
        }

        // Account & Theme Card
        item {
            GlassCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, contentDescription = null, tint = glass.accentPrimary)
                        Text("Mode Gelap", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = isDark, onCheckedChange = { onToggleTheme() }, modifier = Modifier.testTag("settings_theme_switch"))
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassDivider)
                Text("Akun Google Terhubung", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                Text(userEmail.ifBlank { "Pengguna Google" }, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Keluar dari Akun")
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        val bmp = remember(photo.imageBase64) { decodeBase64(photo.imageBase64) }
        Dialog(onDismissRequest = { previewPhoto = null }) {
            GlassCard(padding = 14.dp, cornerRadius = 24.dp) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = photo.note,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(photo.date, style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
                if (photo.note.isNotBlank()) Text(photo.note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    pendingPhotoDelete?.let { photo ->
        CustomConfirmDialog(
            title = "Hapus Foto Progres?",
            message = "Foto tanggal ${photo.date} akan dihapus permanen.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeletePhoto(photo.id)
                pendingPhotoDelete = null
            },
            onDismiss = { pendingPhotoDelete = null }
        )
    }

    pendingImportJson?.let { raw ->
        CustomConfirmDialog(
            title = "Impor Backup JSON?",
            message = "Pengaturan shift, lokasi sholat, dan tugas dari file backup akan diterapkan ke akunmu.",
            confirmText = "Impor Sekarang",
            onConfirm = {
                onImportBackupJson(raw)
                pendingImportJson = null
            },
            onDismiss = { pendingImportJson = null }
        )
    }

    if (confirmSignOut) {
        CustomConfirmDialog(
            title = "Keluar Akun?",
            message = "Data kamu tetap tersimpan aman di cloud dan bisa diakses lagi saat masuk kembali.",
            confirmText = "Keluar",
            isDestructive = true,
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false }
        )
    }
}

private fun decodeBase64(b64: String) = try {
    val bytes = Base64.decode(b64, Base64.NO_WRAP)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
} catch (_: Exception) {
    null
}
