package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GuideItem
import com.example.data.PrepTask
import com.example.data.PrepTiming
import com.example.data.Trip
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState

enum class PrepGuideSubTab(val labelJa: String) {
    TASKS("タスク・通知"),
    GUIDE("現地ガイド")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepTasksScreen(
    trip: Trip,
    tasksState: UiState<List<PrepTask>>,
    guideItemsState: UiState<List<GuideItem>>,
    unpackedCount: Int,
    onToggleTask: (PrepTask) -> Unit,
    onEditTask: (PrepTask) -> Unit,
    onDeleteTask: (PrepTask) -> Unit,
    onAddTask: () -> Unit,
    onAddStarterTasks: () -> Unit,
    onSaveTripNotes: (String) -> Unit,
    onOpenAiGuide: () -> Unit,
    onAddStarterCarryOnRules: () -> Unit,
    onAddGuideItem: () -> Unit,
    onDeleteGuideItem: (GuideItem) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember { mutableStateOf(PrepGuideSubTab.TASKS) }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            PrepGuideSubTab.entries.forEachIndexed { idx, sub ->
                SegmentedButton(
                    selected = activeSubTab == sub,
                    onClick = { activeSubTab = sub },
                    shape = SegmentedButtonDefaults.itemShape(idx, PrepGuideSubTab.entries.size),
                    icon = {
                        Icon(
                            imageVector = if (sub == PrepGuideSubTab.TASKS) Icons.Rounded.TaskAlt else Icons.Rounded.Explore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("prep_subtab_${sub.name.lowercase()}")
                ) {
                    Text(sub.labelJa, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (activeSubTab == PrepGuideSubTab.TASKS) {
            when (tasksState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) {
                            Text(
                                text = tasksState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val tasks = tasksState.data
                    val doneCount = tasks.count { it.completed }
                    val progress = if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size.toFloat()
                    val grouped = remember(tasks) {
                        tasks.groupBy { it.resolvedTiming }.toSortedMap(compareBy { it.ordinal })
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "tasks_summary") {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("出発までの準備タスク", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "$doneCount / ${tasks.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = OutfitDisplayFamily,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        strokeCap = StrokeCap.Round,
                                        color = if (progress >= 1f && tasks.isNotEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = onAddStarterTasks,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("tasks_add_starter_button")
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("定番タスクを追加", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = onAddTask,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("tasks_quick_add_button")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("追加", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (tasks.isEmpty()) {
                            item(key = "tasks_empty") {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("出発前のやることリストを作成しましょう", style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "予約確認や充電、出発当日の戸締まりなど時期ごとに整理できます。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            grouped.forEach { (timing, phaseTasks) ->
                                item(key = "phase_${timing.name}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = timing.labelJa,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                items(items = phaseTasks, key = { it.id }) { task ->
                                    PrepTaskCard(
                                        task = task,
                                        onToggle = { onToggleTask(task) },
                                        onClick = { onEditTask(task) },
                                        onDelete = { onDeleteTask(task) }
                                    )
                                }
                            }
                        }

                        item(key = "departure_reminders_card") {
                            DepartureRemindersCard(
                                trip = trip,
                                unpackedCount = unpackedCount,
                                onFeedback = onFeedback
                            )
                        }

                        item(key = "trip_notes_card") {
                            TripNotesCard(
                                initialNotes = trip.notes,
                                onSaveNotes = onSaveTripNotes
                            )
                        }
                    }
                }
            }
        } else {
            when (guideItemsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) {
                            Text(
                                text = guideItemsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val items = guideItemsState.data
                    val grouped = remember(items) {
                        items.groupBy { it.resolvedKind }.toSortedMap(compareBy { it.ordinal })
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "guide_header") {
                            LocalGuideHeaderCard(
                                destination = trip.destination,
                                itemCount = items.size,
                                onOpenAiGuide = onOpenAiGuide,
                                onAddStarterRules = onAddStarterCarryOnRules,
                                onAddCustomGuide = onAddGuideItem
                            )
                        }
                        if (items.isEmpty()) {
                            item(key = "guide_empty") {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("まだ現地ガイドが登録されていません", style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "「AIで自動作成」をタップすると、${trip.destination}の緊急連絡先・現地フレーズ・マナーを一括作成できます。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            grouped.forEach { (kind, kindItems) ->
                                item(key = "guide_kind_${kind.name}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = kind.icon(),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = kind.labelJa,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                items(items = kindItems, key = { it.id }) { guideItem ->
                                    GuideItemCard(
                                        item = guideItem,
                                        onDelete = { onDeleteGuideItem(guideItem) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrepTaskCard(
    task: PrepTask,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (task.completed) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("prep_task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .testTag("prep_task_toggle_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(26.dp),
                    shape = CircleShape,
                    color = if (task.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        2.dp,
                        if (task.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    if (task.completed) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (task.completed) FontWeight.Normal else FontWeight.Medium,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.assigneeName.isNotBlank() || task.note.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (task.assigneeName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = "担当:${task.assigneeName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (task.note.isNotBlank()) {
                            Text(
                                text = task.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("prep_task_delete_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TripNotesCard(
    initialNotes: String,
    onSaveNotes: (String) -> Unit
) {
    var draft by remember(initialNotes) { mutableStateOf(initialNotes) }
    val isDirty = draft.trim() != initialNotes.trim()

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("旅行メモ・控え", style = MaterialTheme.typography.titleMedium)
                }
                if (isDirty) {
                    Button(
                        onClick = { onSaveNotes(draft.trim()) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("trip_notes_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 500) draft = it },
                placeholder = { Text("便名・ホテル住所・緊急連絡先などをメモしておけます") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_inline_notes_input")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepTaskEditorSheet(
    initialTask: PrepTask?,
    memberSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (title: String, timing: PrepTiming, assigneeName: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialTask) { mutableStateOf(initialTask?.title ?: "") }
    var timing by remember(initialTask) { mutableStateOf(initialTask?.resolvedTiming ?: PrepTiming.WEEK_BEFORE) }
    var assigneeName by remember(initialTask) { mutableStateOf(initialTask?.assigneeName ?: "") }
    var note by remember(initialTask) { mutableStateOf(initialTask?.note ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialTask == null) "準備タスクを追加" else "準備タスクを編集",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it; validationError = null },
                label = { Text("タスク名 *") },
                placeholder = { Text("例：オンラインチェックインを済ませる") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prep_task_title_input")
            )

            Text(
                text = "実施タイミング",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrepTiming.entries.forEach { phase ->
                    FilterChip(
                        selected = timing == phase,
                        onClick = { timing = phase },
                        label = { Text(phase.labelJa) }
                    )
                }
            }

            OutlinedTextField(
                value = assigneeName,
                onValueChange = { if (it.length <= 40) assigneeName = it },
                label = { Text("担当者（任意）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (memberSuggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("全員") + memberSuggestions).distinct().forEach { suggestion ->
                        FilterChip(
                            selected = assigneeName == suggestion,
                            onClick = { assigneeName = if (assigneeName == suggestion) "" else suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("メモ（任意）") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prep_task_note_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            validationError = "タスク名を入力してください"
                        } else {
                            onSave(title.trim(), timing, assigneeName.trim(), note.trim())
                        }
                    },
                    modifier = Modifier.testTag("prep_task_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
