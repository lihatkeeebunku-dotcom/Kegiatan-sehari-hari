package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DEFAULT_WIDGET_ORDER
import com.example.data.PrayerSchedule
import com.example.data.ShiftCode
import com.example.data.TaskItem
import com.example.data.UserProfile
import com.example.data.WidgetLabels
import com.example.data.computeWorkoutStreak
import com.example.data.formatIndonesianDate
import com.example.data.formatShortDayLabel
import com.example.data.isoOffsetDays
import com.example.data.todayIso
import com.example.data.tomorrowIso
import com.example.ui.components.AiBadge
import com.example.ui.components.CapsuleStreakChart
import com.example.ui.components.GlassCard
import com.example.ui.components.PartnerInitialsRow
import com.example.ui.components.PrayerArcGauge
import com.example.ui.components.ProgressRing
import com.example.ui.components.ShiftBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    userName: String,
    profile: UserProfile,
    tasks: List<TaskItem>,
    prayerSchedule: PrayerSchedule,
    aiLoading: Boolean,
    onRunAutoReminders: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onToggleWorkoutToday: () -> Unit,
    onSaveWidgetConfig: (List<String>, Boolean) -> Unit,
    onNavigateTab: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    val today = todayIso()
    val tomorrow = tomorrowIso()
    val shiftToday = ShiftCode.fromCode(profile.shifts[today])
    val shiftTomorrow = ShiftCode.fromCode(profile.shifts[tomorrow])
    val rangeToday = profile.shiftHours.rangeFor(shiftToday)
    val partnersToday = profile.shiftPartners[today].orEmpty()
    val compact = profile.compactWidgets
    val activeOrder = profile.widgets.ifEmpty { DEFAULT_WIDGET_ORDER }

    var showWidgetSheet by remember { mutableStateOf(false) }

    val activeTasks = remember(tasks) { tasks.filter { !it.completed } }
    val completedCount = remember(tasks) { tasks.count { it.completed } }
    val totalCount = tasks.size
    val taskProgress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val streak = remember(profile.workoutDoneMap) { computeWorkoutStreak(profile.workoutDoneMap) }
    val workoutDoneToday = profile.workoutDoneMap[today] == true
    val last10Days = remember(profile.workoutDoneMap) {
        (9 downTo 0).map { offset ->
            val iso = isoOffsetDays(offset)
            formatShortDayLabel(iso) to (profile.workoutDoneMap[iso] == true)
        }
    }

    val widgetBuilders: Map<String, @Composable () -> Unit> = mapOf(
        "shift" to {
            ShiftHeroCard(
                shiftToday = shiftToday,
                rangeText = rangeToday?.displayText() ?: if (shiftToday == ShiftCode.L) "Waktunya istirahat penuh" else "Ketuk untuk atur jadwal",
                partners = partnersToday,
                shiftTomorrow = shiftTomorrow,
                compact = compact,
                onClick = { onNavigateTab("shift") }
            )
        },
        "ai_reminder" to {
            AiReminderCard(
                aiLoading = aiLoading,
                activeTaskCount = activeTasks.size,
                compact = compact,
                onRunAutoReminders = {
                    onRunAutoReminders()
                    onNavigateTab("tugas")
                }
            )
        },
        "prayer" to {
            PrayerCenterpieceCard(
                locationLabel = profile.loc.label,
                tz = profile.loc.tz,
                schedule = prayerSchedule,
                compact = compact,
                onClick = { onNavigateTab("sholat") }
            )
        },
        "tasks" to {
            FocusTasksCard(
                focusTasks = activeTasks.take(if (compact) 2 else 4),
                completedCount = completedCount,
                totalCount = totalCount,
                progress = taskProgress,
                compact = compact,
                onToggleTask = onToggleTask,
                onSeeAll = { onNavigateTab("tugas") }
            )
        },
        "workout" to {
            WorkoutStreakCard(
                streak = streak,
                doneToday = workoutDoneToday,
                days = last10Days,
                compact = compact,
                onToggleToday = onToggleWorkoutToday,
                onOpenWorkout = { onNavigateTab("workout") }
            )
        }
    )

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatIndonesianDate(today),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                    Text(
                        text = "Halo, ${userName.substringBefore(" ").ifBlank { "Sahabat" }}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showWidgetSheet = true },
                    modifier = Modifier.testTag("home_customize_widgets_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Atur widget Beranda",
                        tint = glass.textPrimary
                    )
                }
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 840.dp
                if (isWide) {
                    // Layout A: 3-Column Balanced Bento
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            listOf("shift", "ai_reminder").filter { it in activeOrder }.forEach { id ->
                                widgetBuilders[id]?.invoke()
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1.1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if ("prayer" in activeOrder) widgetBuilders["prayer"]?.invoke()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            listOf("tasks", "workout").filter { it in activeOrder }.forEach { id ->
                                widgetBuilders[id]?.invoke()
                            }
                        }
                    }
                } else {
                    // Handheld vertical Bento following user's saved widget order
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        activeOrder.forEach { id ->
                            widgetBuilders[id]?.invoke()
                        }
                    }
                }
            }
        }
    }

    if (showWidgetSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftOrder by remember(profile.widgets) {
            mutableStateOf(
                (activeOrder + DEFAULT_WIDGET_ORDER.filterNot { it in activeOrder }).toMutableList()
            )
        }
        var draftVisible by remember(profile.widgets) {
            mutableStateOf(activeOrder.toSet())
        }
        var draftCompact by remember(profile.compactWidgets) {
            mutableStateOf(profile.compactWidgets)
        }

        ModalBottomSheet(
            onDismissRequest = { showWidgetSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Atur Widget Beranda",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode ringkas", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = draftCompact,
                        onCheckedChange = { draftCompact = it },
                        modifier = Modifier.testTag("compact_widgets_switch")
                    )
                }
                HorizontalDivider(color = glass.glassDivider)
                draftOrder.forEachIndexed { idx, id ->
                    val visible = id in draftVisible
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Switch(
                                checked = visible,
                                onCheckedChange = { checked ->
                                    draftVisible = if (checked) draftVisible + id else draftVisible - id
                                }
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = WidgetLabels.labelFor(id),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                        Row {
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    val copy = draftOrder.toMutableList()
                                    val tmp = copy[idx - 1]
                                    copy[idx - 1] = copy[idx]
                                    copy[idx] = tmp
                                    draftOrder = copy
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Geser naik")
                            }
                            IconButton(
                                enabled = idx < draftOrder.lastIndex,
                                onClick = {
                                    val copy = draftOrder.toMutableList()
                                    val tmp = copy[idx + 1]
                                    copy[idx + 1] = copy[idx]
                                    copy[idx] = tmp
                                    draftOrder = copy
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Geser turun")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        val finalOrder = draftOrder.filter { it in draftVisible }.ifEmpty { listOf("shift") }
                        onSaveWidgetConfig(finalOrder, draftCompact)
                        showWidgetSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_widgets_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Simpan Tampilan")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ShiftHeroCard(
    shiftToday: ShiftCode,
    rangeText: String,
    partners: List<String>,
    shiftTomorrow: ShiftCode,
    compact: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val (bgTint, fgTint) = glass.shiftColors(shiftToday)
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("home_shift_hero_card"),
        padding = if (compact) 14.dp else 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SHIFT HARI INI",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            ShiftBadge(code = shiftToday, showFullLabel = true)
        }
        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 46.dp else 56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgTint),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = shiftToday.code.ifBlank { "-" },
                    style = MonoNumberStyle.copy(
                        fontSize = if (compact) 22.sp else 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = fgTint
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shiftToday.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Text(
                    text = rangeText,
                    style = MonoNumberStyle.copy(fontSize = 13.sp),
                    color = glass.textSecondary
                )
            }
        }
        if (!compact) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Partner Jaga",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(6.dp))
            PartnerInitialsRow(partners = partners)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = glass.glassDivider)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Besok",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textSecondary
                )
                ShiftBadge(code = shiftTomorrow, showFullLabel = true)
            }
        }
    }
}

@Composable
private fun AiReminderCard(
    aiLoading: Boolean,
    activeTaskCount: Int,
    compact: Boolean,
    onRunAutoReminders: () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("home_ai_reminder_card"),
        isAi = true,
        padding = if (compact) 14.dp else 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pengingat Otomatis AI",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            AiBadge("Gemini")
        }
        if (!compact) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Jadwalkan ulang $activeTaskCount tugas aktif agar bebas bentrok dengan jam shift dan 5 waktu sholat Kemenag.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRunAutoReminders,
            enabled = !aiLoading,
            modifier = Modifier.fillMaxWidth().testTag("home_auto_reminders_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = glass.accentPrimary)
        ) {
            if (aiLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Rekomendasikan Jadwal")
            }
        }
    }
}

@Composable
private fun PrayerCenterpieceCard(
    locationLabel: String,
    tz: String,
    schedule: PrayerSchedule,
    compact: Boolean,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("home_prayer_card"),
        padding = if (compact) 14.dp else 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "JADWAL SHOLAT KEMENAG",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            Text(
                text = "$locationLabel · $tz",
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        PrayerArcGauge(
            progress = schedule.progressFraction,
            nextName = schedule.nextPrayer.name,
            nextTime = schedule.nextPrayer.timeText,
            countdown = schedule.countdownText
        )
        if (!compact) {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                schedule.entries.forEach { entry ->
                    val isNext = entry.key == schedule.nextPrayer.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isNext) glass.accentPrimary.copy(alpha = 0.14f)
                                else glass.glassSurface.copy(alpha = 0.35f)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isNext) glass.accentPrimary else glass.textPrimary
                        )
                        Text(
                            text = entry.timeText,
                            style = MonoNumberStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isNext) glass.accentPrimary else glass.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTasksCard(
    focusTasks: List<TaskItem>,
    completedCount: Int,
    totalCount: Int,
    progress: Float,
    compact: Boolean,
    onToggleTask: (TaskItem) -> Unit,
    onSeeAll: () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("home_tasks_card"),
        padding = if (compact) 14.dp else 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TUGAS FOKUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Text(
                    text = "$completedCount dari $totalCount selesai",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                TextButton(
                    onClick = onSeeAll,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Lihat semua tugas")
                }
            }
            ProgressRing(
                progress = progress,
                centerText = "${(progress * 100).toInt()}%"
            )
        }
        if (focusTasks.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Semua tugas beres! Tambah lewat input cepat AI di tab Tugas.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        } else {
            Spacer(Modifier.height(6.dp))
            focusTasks.forEach { task ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleTask(task) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (task.completed) "Selesai" else "Tandai selesai",
                        tint = if (task.completed) glass.accentSecondary else glass.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else null
                            ),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (task.reminderTime.isNotBlank()) {
                            Text(
                                text = "Pengingat ${task.reminderTime} · ${task.project}",
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutStreakCard(
    streak: Int,
    doneToday: Boolean,
    days: List<Pair<String, Boolean>>,
    compact: Boolean,
    onToggleToday: () -> Unit,
    onOpenWorkout: () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("home_workout_card"),
        padding = if (compact) 14.dp else 18.dp,
        onClick = onOpenWorkout
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "WORKOUT & STREAK",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = glass.accentSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$streak hari berturut-turut",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.height(14.dp))
            CapsuleStreakChart(days = days)
        }
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = onToggleToday,
            modifier = Modifier.fillMaxWidth().testTag("home_workout_done_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(if (doneToday) "Selesai Hari Ini" else "Tandai Workout Selesai")
        }
    }
}
