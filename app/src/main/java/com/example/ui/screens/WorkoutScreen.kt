package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ShiftCode
import com.example.data.UserProfile
import com.example.data.WorkoutChecklistItem
import com.example.data.WorkoutPlan
import com.example.data.computeWorkoutStreak
import com.example.data.todayIso
import com.example.ui.components.AiBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.ShiftBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    profile: UserProfile,
    chatMessages: List<ChatMessage>,
    streamingText: String?,
    workoutPlan: WorkoutPlan?,
    checklist: List<WorkoutChecklistItem>,
    aiLoading: Boolean,
    aiError: String?,
    onSendChat: (String) -> Unit,
    onGeneratePlan: (String, Int, String) -> Unit,
    onGenerateChecklist: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onToggleWorkoutToday: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val today = todayIso()
    val shiftToday = ShiftCode.fromCode(profile.shifts[today])
    val streak = remember(profile.workoutDoneMap) { computeWorkoutStreak(profile.workoutDoneMap) }
    val doneToday = profile.workoutDoneMap[today] == true

    var activeSection by remember { mutableStateOf("chat") } // "chat", "plan", "checklist"
    var chatInput by remember { mutableStateOf("") }
    var conditionInput by remember { mutableStateOf("Cukup segar") }
    var durationInput by remember { mutableIntStateOf(15) }
    var complaintsInput by remember { mutableStateOf("") }

    // Timer state for plan exercises
    var activeExerciseIdx by remember { mutableIntStateOf(-1) }
    var isRestPhase by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeExerciseIdx, isRestPhase, secondsLeft) {
        if (activeExerciseIdx >= 0 && workoutPlan != null) {
            if (secondsLeft > 0) {
                delay(1000L)
                secondsLeft--
            } else {
                val ex = workoutPlan.exercises.getOrNull(activeExerciseIdx)
                if (ex != null && !isRestPhase && ex.restSeconds > 0) {
                    isRestPhase = true
                    secondsLeft = ex.restSeconds
                } else {
                    val next = activeExerciseIdx + 1
                    if (next < workoutPlan.exercises.size) {
                        activeExerciseIdx = next
                        isRestPhase = false
                        secondsLeft = workoutPlan.exercises[next].durationSeconds
                    } else {
                        activeExerciseIdx = -1
                        isRestPhase = false
                    }
                }
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_workout_banner_1798131388727)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_workout_banner_1798131388727,
                    contentDescription = "Ilustrasi kebugaran Workout AI",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color(0x22000000), Color(0xAA161B3B)))
                        )
                        .padding(18.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ShiftBadge(shiftToday, showFullLabel = true)
                            Surface(color = Color(0x44FFFFFF), shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = "Streak $streak hari",
                                    style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Pelatih Workout AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onToggleWorkoutToday,
                    modifier = Modifier.weight(1f).testTag("workout_done_toggle"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (doneToday) "Selesai Hari Ini" else "Tandai Selesai")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = activeSection == "chat", onClick = { activeSection = "chat" }, label = { Text("Obrolan AI") })
                FilterChip(selected = activeSection == "plan", onClick = { activeSection = "plan" }, label = { Text("Rencana Latihan") })
                FilterChip(selected = activeSection == "checklist", onClick = { activeSection = "checklist" }, label = { Text("Ceklist") })
            }
        }

        if (!aiError.isNullOrBlank()) {
            item {
                GlassCard(padding = 12.dp) {
                    Text(aiError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        when (activeSection) {
            "chat" -> {
                item {
                    GlassCard(isAi = true, padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            chatMessages.forEach { msg ->
                                val isUser = msg.role == "user"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    Surface(
                                        color = when {
                                            msg.isWarning -> MaterialTheme.colorScheme.errorContainer
                                            isUser -> glass.accentPrimary
                                            else -> glass.glassSurface
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth(0.88f)
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (msg.isWarning) {
                                                Icon(
                                                    Icons.Rounded.WarningAmber,
                                                    contentDescription = "Peringatan keselamatan",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = when {
                                                    msg.isWarning -> MaterialTheme.colorScheme.onErrorContainer
                                                    isUser -> Color.White
                                                    else -> glass.textPrimary
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (streamingText != null) {
                                Surface(color = glass.glassSurface, shape = RoundedCornerShape(16.dp)) {
                                    Text(
                                        text = streamingText.ifBlank { "Mengetik saran aman..." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textPrimary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
                                placeholder = { Text("Tanya latihan aman sesuai shift...") },
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("trainer_chat_input")
                            )
                            IconButton(
                                onClick = {
                                    val t = chatInput
                                    chatInput = ""
                                    onSendChat(t)
                                },
                                enabled = chatInput.isNotBlank() && streamingText == null,
                                modifier = Modifier.testTag("trainer_chat_send")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim pesan", tint = glass.accentPrimary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                onGenerateChecklist()
                                activeSection = "checklist"
                            },
                            enabled = !aiLoading && chatMessages.size >= 2,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buat Ceklist dari Obrolan")
                        }
                    }
                }
            }

            "plan" -> {
                item {
                    GlassCard(isAi = true, padding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Generator Rencana Tanpa Alat", style = MaterialTheme.typography.titleMedium)
                            AiBadge("Aman")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Kondisi energi saat ini", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Lelah", "Kurang tidur", "Cukup segar", "Berenergi").forEach { c ->
                                FilterChip(selected = conditionInput == c, onClick = { conditionInput = c }, label = { Text(c) })
                            }
                        }
                        Text("Durasi (menit)", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10, 15, 20, 30).forEach { m ->
                                FilterChip(selected = durationInput == m, onClick = { durationInput = m }, label = { Text("$m mnt") })
                            }
                        }
                        OutlinedTextField(
                            value = complaintsInput,
                            onValueChange = { complaintsInput = it },
                            label = { Text("Keluhan tubuh terbaru (opsional)") },
                            placeholder = { Text("Misal: punggung kaku, lutut sensitif") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onGeneratePlan(conditionInput, durationInput, complaintsInput) },
                            enabled = !aiLoading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("generate_workout_plan_button")
                        ) {
                            if (aiLoading) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Buat Rencana Latihan Aman")
                            }
                        }
                    }
                }

                if (workoutPlan != null) {
                    item {
                        GlassCard(padding = 16.dp) {
                            Text(workoutPlan.title, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                            Text(
                                "${workoutPlan.intensityLabel} · ${workoutPlan.durationMinutes} menit",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(workoutPlan.safetyNote, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                            Spacer(Modifier.height(12.dp))

                            if (activeExerciseIdx >= 0 && activeExerciseIdx < workoutPlan.exercises.size) {
                                val currentEx = workoutPlan.exercises[activeExerciseIdx]
                                Surface(
                                    color = glass.accentPrimary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (isRestPhase) "ISTIRAHAT" else currentEx.phase.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.accentPrimary
                                            )
                                            Text(currentEx.name, style = MaterialTheme.typography.titleMedium)
                                            Text(currentEx.repsOrNote, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                                        }
                                        Text(
                                            text = "${secondsLeft}d",
                                            style = MonoNumberStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                                            color = glass.accentPrimary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { activeExerciseIdx = -1 }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hentikan Timer")
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            workoutPlan.exercises.forEachIndexed { idx, ex ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (idx == activeExerciseIdx) glass.accentSecondary.copy(alpha = 0.14f)
                                            else glass.glassSurface.copy(alpha = 0.35f)
                                        )
                                        .clickable {
                                            activeExerciseIdx = idx
                                            isRestPhase = false
                                            secondsLeft = ex.durationSeconds
                                        }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ex.phase} · ${ex.name}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text(
                                            "${ex.durationSeconds}d kerja / ${ex.restSeconds}d istirahat · ${ex.repsOrNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glass.textSecondary
                                        )
                                    }
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Mulai timer", tint = glass.accentPrimary)
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }

            "checklist" -> {
                item {
                    GlassCard(isAi = true, padding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ceklist Latihan Harian", style = MaterialTheme.typography.titleMedium)
                            AiBadge("Auto")
                        }
                        Spacer(Modifier.height(8.dp))
                        if (checklist.isEmpty()) {
                            Text(
                                "Belum ada ceklist. Mulai obrolan di tab Obrolan AI lalu tekan \"Buat Ceklist dari Obrolan\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        } else {
                            checklist.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleChecklistItem(item.id) }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (item.checked) glass.accentSecondary else glass.accentPrimary
                                    )
                                    Text(item.text, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onGenerateChecklist,
                            enabled = !aiLoading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Segarkan Ceklist dari Obrolan")
                        }
                    }
                }
            }
        }
    }
}
