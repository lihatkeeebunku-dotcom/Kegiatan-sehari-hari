package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ScannedShiftRow
import com.example.data.ShiftCode
import com.example.data.ShiftHours
import com.example.data.ShiftTimeRange
import com.example.data.UserProfile
import com.example.data.formatIndonesianDate
import com.example.data.normalizeTime
import com.example.data.todayIso
import com.example.ui.components.AiBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.PartnerInitialsRow
import com.example.ui.components.ShiftBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftScreen(
    profile: UserProfile,
    aiLoading: Boolean,
    aiError: String?,
    scannedRows: List<ScannedShiftRow>,
    onSetShift: (String, ShiftCode) -> Unit,
    onSetPartners: (String, List<String>) -> Unit,
    onSaveShiftHours: (ShiftHours) -> Unit,
    onScanPhoto: (android.net.Uri, String) -> Unit,
    onApplyScannedRow: (ScannedShiftRow, List<ScannedShiftRow>) -> Unit,
    onClearScannedRows: () -> Unit,
    onClearAiError: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val context = LocalContext.current
    val initCal = remember { Calendar.getInstance() }
    var currentYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var currentMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) } // 0-indexed
    var selectedDateIso by remember { mutableStateOf<String?>(null) }
    var showHoursSheet by remember { mutableStateOf(false) }

    val yearMonthPrefix = remember(currentYear, currentMonth) {
        String.format(Locale.US, "%04d-%02d", currentYear, currentMonth + 1)
    }
    val monthTitle = remember(currentYear, currentMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(cal.time)
    }
    val (firstDayOffset, daysInMonth) = remember(currentYear, currentMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
        offset to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onScanPhoto(uri, yearMonthPrefix)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Jadwal Shift & Partner",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary
                )
                IconButton(
                    onClick = { showHoursSheet = true },
                    modifier = Modifier.testTag("shift_hours_settings_button")
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = "Atur jam shift", tint = glass.textPrimary)
                }
            }
        }

        // AI Shift Scanner Card
        item {
            GlassCard(isAi = true, padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pemindai Foto Jadwal AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    AiBadge("Vision")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pilih foto tabel jadwal kerja bulan $monthTitle. AI otomatis membaca kode P/S/M/L & partner jaga.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !aiLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("scan_shift_button")
                ) {
                    if (aiLoading) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Memindai jadwal...")
                    } else {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih Foto Tabel Shift")
                    }
                }
                if (!aiError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = aiError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearAiError) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                        }
                    }
                }
            }
        }

        // Scanned Rows Selection
        if (scannedRows.isNotEmpty()) {
            item {
                GlassCard(isAi = true, padding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pilih Namamu (${scannedRows.size} baris)",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.accentPrimary
                        )
                        TextButton(onClick = onClearScannedRows) { Text("Batal") }
                    }
                    Spacer(Modifier.height(6.dp))
                    scannedRows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onApplyScannedRow(row, scannedRows) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${row.entries.size} hari terbaca",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = glass.accentPrimary)
                        }
                        HorizontalDivider(color = glass.glassDivider)
                    }
                }
            }
        }

        // Monthly Calendar Card
        item {
            GlassCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (currentMonth == 0) {
                            currentMonth = 11; currentYear--
                        } else currentMonth--
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Bulan lalu")
                    }
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.textPrimary
                    )
                    IconButton(onClick = {
                        if (currentMonth == 11) {
                            currentMonth = 0; currentYear++
                        } else currentMonth++
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Bulan depan")
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                val totalCells = firstDayOffset + daysInMonth
                val weeks = (totalCells + 6) / 7
                val today = todayIso()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (w in 0 until weeks) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (dow in 0 until 7) {
                                val cellIndex = w * 7 + dow
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val iso = String.format(Locale.US, "%s-%02d", yearMonthPrefix, dayNum)
                                    val code = ShiftCode.fromCode(profile.shifts[iso])
                                    val hasPartners = !profile.shiftPartners[iso].isNullOrEmpty()
                                    val (bg, fg) = glass.shiftColors(code)
                                    val isToday = iso == today

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.9f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bg)
                                            .border(
                                                width = if (isToday) 2.dp else 1.dp,
                                                color = if (isToday) glass.accentPrimary else fg.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedDateIso = iso },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNum",
                                                style = MonoNumberStyle.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = fg
                                            )
                                            if (code != ShiftCode.NONE) {
                                                Text(
                                                    text = code.code,
                                                    style = MonoNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                    color = fg
                                                )
                                            }
                                            if (hasPartners) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(fg.copy(alpha = 0.7f))
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShiftBadge(ShiftCode.P, showFullLabel = false)
                    Text("Pagi", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                    ShiftBadge(ShiftCode.S, showFullLabel = false)
                    Text("Siang", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                    ShiftBadge(ShiftCode.M, showFullLabel = false)
                    Text("Malam", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                    ShiftBadge(ShiftCode.L, showFullLabel = false)
                    Text("Libur", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        }

        // Custom Hours Summary Card
        item {
            GlassCard(padding = 16.dp, onClick = { showHoursSheet = true }) {
                Text("Jam Kerja Kustom", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pagi (P)", style = MaterialTheme.typography.bodyMedium)
                    Text(profile.shiftHours.P.displayText(), style = MonoNumberStyle.copy(fontSize = 13.sp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Siang (S)", style = MaterialTheme.typography.bodyMedium)
                    Text(profile.shiftHours.S.displayText(), style = MonoNumberStyle.copy(fontSize = 13.sp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Malam (M)", style = MaterialTheme.typography.bodyMedium)
                    Text(profile.shiftHours.M.displayText(), style = MonoNumberStyle.copy(fontSize = 13.sp))
                }
            }
        }
    }

    selectedDateIso?.let { iso ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val initialShift = ShiftCode.fromCode(profile.shifts[iso])
        var draftShift by remember(iso) { mutableStateOf(initialShift) }
        var draftPartners by remember(iso) { mutableStateOf(profile.shiftPartners[iso].orEmpty()) }
        var newPartner by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { selectedDateIso = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(formatIndonesianDate(iso), style = MaterialTheme.typography.titleLarge)
                Text("Pilih Shift", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShiftCode.entries.forEach { sc ->
                        FilterChip(
                            selected = draftShift == sc,
                            onClick = { draftShift = sc },
                            label = { Text(if (sc == ShiftCode.NONE) "Kosong" else sc.shortLabel) }
                        )
                    }
                }
                HorizontalDivider(color = glass.glassDivider)
                Text("Partner Jaga", style = MaterialTheme.typography.labelLarge)
                PartnerInitialsRow(draftPartners)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPartner,
                        onValueChange = { newPartner = it },
                        placeholder = { Text("Nama partner jaga...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newPartner.isNotBlank()) {
                            draftPartners = (draftPartners + newPartner.trim()).distinct()
                            newPartner = ""
                        }
                    }) { Text("Tambah") }
                }
                draftPartners.forEach { name ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { draftPartners = draftPartners.filterNot { it == name } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus partner", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Button(
                    onClick = {
                        onSetShift(iso, draftShift)
                        onSetPartners(iso, draftPartners)
                        selectedDateIso = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_shift_day_button")
                ) {
                    Text("Simpan Jadwal Tanggal Ini")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showHoursSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var pStart by remember { mutableStateOf(profile.shiftHours.P.start) }
        var pEnd by remember { mutableStateOf(profile.shiftHours.P.end) }
        var sStart by remember { mutableStateOf(profile.shiftHours.S.start) }
        var sEnd by remember { mutableStateOf(profile.shiftHours.S.end) }
        var mStart by remember { mutableStateOf(profile.shiftHours.M.start) }
        var mEnd by remember { mutableStateOf(profile.shiftHours.M.end) }
        var mNextDay by remember { mutableStateOf(profile.shiftHours.M.nextDay) }

        ModalBottomSheet(onDismissRequest = { showHoursSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pengaturan Jam Kerja Shift", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(pStart, { pStart = it }, label = { Text("Pagi Mulai") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(pEnd, { pEnd = it }, label = { Text("Pagi Selesai") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sStart, { sStart = it }, label = { Text("Siang Mulai") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(sEnd, { sEnd = it }, label = { Text("Siang Selesai") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(mStart, { mStart = it }, label = { Text("Malam Mulai") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(mEnd, { mEnd = it }, label = { Text("Malam Selesai") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shift Malam lintas hari (nextDay)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = mNextDay, onCheckedChange = { mNextDay = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showHoursSheet = false }, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = {
                            onSaveShiftHours(
                                ShiftHours(
                                    P = ShiftTimeRange(normalizeTime(pStart, "07:00"), normalizeTime(pEnd, "14:00"), false),
                                    S = ShiftTimeRange(normalizeTime(sStart, "14:00"), normalizeTime(sEnd, "21:00"), false),
                                    M = ShiftTimeRange(normalizeTime(mStart, "21:00"), normalizeTime(mEnd, "07:00"), mNextDay)
                                )
                            )
                            showHoursSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Simpan") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
