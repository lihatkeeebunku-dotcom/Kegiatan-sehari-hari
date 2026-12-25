package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AutoReminderSuggestion
import com.example.data.SmartTaskResult
import com.example.data.SubTaskItem
import com.example.data.TASK_PROJECTS
import com.example.data.TASK_REPEATS
import com.example.data.TaskItem
import com.example.data.normalizeTime
import com.example.data.todayIso
import com.example.ui.components.AiBadge
import com.example.ui.components.CustomConfirmDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.PriorityBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    aiLoading: Boolean,
    aiError: String?,
    smartPreview: SmartTaskResult?,
    autoReminderPreview: List<AutoReminderSuggestion>,
    onParseSmartTask: (String) -> Unit,
    onDismissSmartPreview: () -> Unit,
    onRunAutoReminders: () -> Unit,
    onApplyAutoReminders: () -> Unit,
    onDismissAutoReminders: () -> Unit,
    onAddTask: (TaskItem) -> Unit,
    onUpdateTask: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearAiError: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var quickInput by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Aktif") }
    var projectFilter by remember { mutableStateOf("Semua") }
    var sortMode by remember { mutableStateOf("Prioritas") }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TaskItem?>(null) }

    val today = todayIso()
    val filtered = remember(tasks, filterMode, projectFilter, sortMode) {
        val base = tasks.filter { t ->
            val passMode = when (filterMode) {
                "Aktif" -> !t.completed
                "Selesai" -> t.completed
                "Hari Ini" -> t.dueDate == today
                else -> true
            }
            val passProject = projectFilter == "Semua" || t.project == projectFilter
            passMode && passProject
        }
        when (sortMode) {
            "Tanggal" -> base.sortedBy { it.dueDate.ifBlank { "9999-99-99" } }
            "Pengingat" -> base.sortedBy { it.reminderTime.ifBlank { "99:99" } }
            else -> base.sortedWith(compareBy<TaskItem> { it.completed }.thenBy { it.priority })
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = glass.accentPrimary,
                contentColor = Color.White,
                modifier = Modifier.padding(bottom = 82.dp).testTag("add_task_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah tugas manual")
            }
        }
    ) { _ ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tugas & Pengingat AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    AiBadge("Smart")
                }
            }

            // Quick Natural Language AI Input
            item {
                GlassCard(isAi = true, padding = 16.dp) {
                    Text(
                        text = "Input Cepat Bahasa Alami",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        placeholder = { Text("Contoh: Beli susu besok sepulang shift pagi prioritas tinggi") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("smart_task_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onParseSmartTask(quickInput) },
                            enabled = quickInput.isNotBlank() && !aiLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("smart_task_submit_button")
                        ) {
                            if (aiLoading) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Proses AI")
                            }
                        }
                        OutlinedButton(
                            onClick = onRunAutoReminders,
                            enabled = !aiLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("auto_reminders_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Jadwal AI")
                        }
                    }
                    if (!aiError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = aiError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearAiError) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup pesan")
                            }
                        }
                    }
                }
            }

            // Smart Task Preview
            if (smartPreview != null) {
                item {
                    GlassCard(isAi = true, padding = 16.dp) {
                        Text(
                            text = "Pratinjau Tugas AI",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.accentPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(smartPreview.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${smartPreview.dueDate} ${smartPreview.dueTime} · ${smartPreview.project} · P${smartPreview.priority} · Ulang: ${smartPreview.repeat}",
                            style = MonoNumberStyle.copy(fontSize = 12.sp),
                            color = glass.textSecondary
                        )
                        Text(
                            text = "Pengingat ${smartPreview.reminderTime}: ${smartPreview.reminderReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.accentSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismissSmartPreview, modifier = Modifier.weight(1f)) {
                                Text("Batal")
                            }
                            Button(
                                onClick = {
                                    onAddTask(
                                        TaskItem(
                                            title = smartPreview.title,
                                            notes = smartPreview.notes,
                                            dueDate = smartPreview.dueDate,
                                            dueTime = smartPreview.dueTime,
                                            priority = smartPreview.priority,
                                            project = smartPreview.project,
                                            repeat = smartPreview.repeat,
                                            reminderTime = smartPreview.reminderTime,
                                            reminderReason = smartPreview.reminderReason
                                        )
                                    )
                                    quickInput = ""
                                    onDismissSmartPreview()
                                },
                                modifier = Modifier.weight(1f).testTag("smart_task_save_button")
                            ) {
                                Text("Simpan")
                            }
                        }
                    }
                }
            }

            // Auto Reminder Preview
            if (autoReminderPreview.isNotEmpty()) {
                item {
                    GlassCard(isAi = true, padding = 16.dp) {
                        Text(
                            text = "Rekomendasi Pengingat Bebas Bentrok",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.accentPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        autoReminderPreview.forEach { s ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(s.taskTitle, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                    Text(s.reminderTime, style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold), color = glass.accentPrimary)
                                }
                                Text(s.reminderReason, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismissAutoReminders, modifier = Modifier.weight(1f)) {
                                Text("Tutup")
                            }
                            Button(
                                onClick = onApplyAutoReminders,
                                modifier = Modifier.weight(1f).testTag("apply_auto_reminders_button")
                            ) {
                                Text("Terapkan Semua")
                            }
                        }
                    }
                }
            }

            // Filters & Sort
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Aktif", "Hari Ini", "Semua", "Selesai").forEach { mode ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(mode) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (listOf("Semua") + TASK_PROJECTS).forEach { proj ->
                            FilterChip(
                                selected = projectFilter == proj,
                                onClick = { projectFilter = proj },
                                label = { Text(proj) }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = {
                                sortMode = when (sortMode) {
                                    "Prioritas" -> "Tanggal"
                                    "Tanggal" -> "Pengingat"
                                    else -> "Prioritas"
                                }
                            },
                            label = { Text("Urut: $sortMode") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 24.dp) {
                        Text(
                            text = "Belum ada tugas di filter ini.",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Ketik kalimat natural di atas atau tekan tombol + untuk menambahkan tugas baru.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { task ->
                    TaskRowCard(
                        task = task,
                        onToggle = { onToggleTask(task) },
                        onToggleSubTask = { subId ->
                            val updatedSubs = task.subTasks.map {
                                if (it.id == subId) it.copy(completed = !it.completed) else it
                            }
                            onUpdateTask(task.copy(subTasks = updatedSubs))
                        },
                        onEdit = { editingTask = task },
                        onDelete = { deleteCandidate = task }
                    )
                }
            }
        }
    }

    if (showCreateSheet || editingTask != null) {
        TaskEditorSheet(
            initial = editingTask,
            onDismiss = {
                showCreateSheet = false
                editingTask = null
            },
            onSave = { task ->
                if (editingTask == null) onAddTask(task) else onUpdateTask(task)
                showCreateSheet = false
                editingTask = null
            }
        )
    }

    deleteCandidate?.let { target ->
        CustomConfirmDialog(
            title = "Hapus Tugas?",
            message = "Tugas \"${target.title}\" akan dihapus permanen dari cloud.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteTask(target.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun TaskRowCard(
    task: TaskItem,
    onToggle: () -> Unit,
    onToggleSubTask: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var expanded by remember { mutableStateOf(false) }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("task_item_card"), padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Batalkan selesai" else "Selesai",
                    tint = if (task.completed) glass.accentSecondary else glass.accentPrimary
                )
            }
            Column(modifier = Modifier.weight(1f).clickable { expanded = !expanded }) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.completed) TextDecoration.LineThrough else null
                    ),
                    color = if (task.completed) glass.textSecondary else glass.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityBadge(task.priority)
                    Surface(
                        color = glass.accentPrimary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = task.project,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (task.repeat != "none") {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = "Berulang",
                            tint = glass.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (task.dueDate.isNotBlank() || task.reminderTime.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            if (task.dueDate.isNotBlank()) append(task.dueDate)
                            if (task.dueTime.isNotBlank()) append(" ${task.dueTime}")
                            if (task.reminderTime.isNotBlank()) append(" · Pengingat ${task.reminderTime}")
                        },
                        style = MonoNumberStyle.copy(fontSize = 11.sp),
                        color = glass.textSecondary
                    )
                }
            }
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Detail tugas"
                )
            }
        }

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = glass.glassDivider)
            Spacer(Modifier.height(8.dp))
            if (task.reminderReason.isNotBlank()) {
                Text(
                    text = "Alasan pengingat AI: ${task.reminderReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.accentPrimary
                )
                Spacer(Modifier.height(4.dp))
            }
            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(6.dp))
            }
            task.subTasks.forEach { st ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSubTask(st.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (st.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (st.completed) glass.accentSecondary else glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = st.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDecoration = if (st.completed) TextDecoration.LineThrough else null
                        ),
                        color = glass.textPrimary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hapus")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
    initial: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: todayIso()) }
    var dueTime by remember { mutableStateOf(initial?.dueTime ?: "") }
    var reminderTime by remember { mutableStateOf(initial?.reminderTime ?: "") }
    var priority by remember { mutableIntStateOf(initial?.priority ?: 2) }
    var project by remember { mutableStateOf(initial?.project ?: "Pribadi") }
    var repeat by remember { mutableStateOf(initial?.repeat ?: "none") }
    var subTasks by remember { mutableStateOf(initial?.subTasks ?: emptyList()) }
    var newSubText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initial == null) "Tambah Tugas Baru" else "Edit Tugas",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul tugas") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Tanggal (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it },
                    label = { Text("Jam") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            OutlinedTextField(
                value = reminderTime,
                onValueChange = { reminderTime = it },
                label = { Text("Pengingat (HH:mm, opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Prioritas", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text("P$p") }
                    )
                }
            }
            Text("Proyek", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TASK_PROJECTS.forEach { proj ->
                    FilterChip(
                        selected = project == proj,
                        onClick = { project = proj },
                        label = { Text(proj) }
                    )
                }
            }
            Text("Pengulangan", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TASK_REPEATS.forEach { r ->
                    FilterChip(
                        selected = repeat == r,
                        onClick = { repeat = r },
                        label = {
                            Text(
                                when (r) {
                                    "daily" -> "Harian"
                                    "weekly" -> "Mingguan"
                                    else -> "Sekali"
                                }
                            )
                        }
                    )
                }
            }
            Text("Sub-tugas (Checklist)", style = MaterialTheme.typography.labelLarge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newSubText,
                    onValueChange = { newSubText = it },
                    placeholder = { Text("Tambah sub-tugas...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newSubText.isNotBlank()) {
                            subTasks = subTasks + SubTaskItem(
                                id = UUID.randomUUID().toString().take(8),
                                title = newSubText.trim()
                            )
                            newSubText = ""
                        }
                    }
                ) {
                    Text("+")
                }
            }
            subTasks.forEach { st ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("• ${st.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { subTasks = subTasks.filterNot { it.id == st.id } }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Hapus sub-tugas", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Button(
                onClick = {
                    val saved = (initial ?: TaskItem()).copy(
                        title = title.trim(),
                        notes = notes.trim(),
                        dueDate = dueDate.trim(),
                        dueTime = if (dueTime.isBlank()) "" else normalizeTime(dueTime, ""),
                        reminderTime = if (reminderTime.isBlank()) "" else normalizeTime(reminderTime, ""),
                        priority = priority,
                        project = project,
                        repeat = repeat,
                        subTasks = subTasks
                    )
                    if (saved.title.isNotEmpty()) onSave(saved)
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan Tugas")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
