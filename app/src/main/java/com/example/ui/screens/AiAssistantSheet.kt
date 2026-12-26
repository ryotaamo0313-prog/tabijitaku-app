package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiGuideSuggestion
import com.example.ai.AiPackingSuggestion
import com.example.ai.AiScheduleSuggestion
import com.example.ai.TravelStylePreset
import com.example.data.TravelDateUtils
import com.example.data.Trip
import com.example.viewmodel.AiGeneratorUiState

enum class AiAssistantMode(val labelJa: String) {
    PACKING("持ち物"),
    ITINERARY("旅程"),
    GUIDE("現地ガイド")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(
    trip: Trip,
    initialMode: AiAssistantMode,
    aiState: AiGeneratorUiState,
    onGeneratePacking: (TravelStylePreset, String) -> Unit,
    onGenerateItinerary: (TravelStylePreset, String) -> Unit,
    onGenerateGuide: () -> Unit,
    onImportPacking: (List<AiPackingSuggestion>) -> Unit,
    onImportSchedule: (List<AiScheduleSuggestion>) -> Unit,
    onImportGuide: (List<AiGuideSuggestion>) -> Unit,
    onResetState: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var selectedStyle by remember { mutableStateOf(TravelStylePreset.SIGHTSEEING) }
    var extraRequest by remember { mutableStateOf("") }

    val selectedIndices = remember { mutableStateListOf<Int>() }
    LaunchedEffect(aiState) {
        selectedIndices.clear()
        when (aiState) {
            is AiGeneratorUiState.PackingResult -> selectedIndices.addAll(aiState.items.indices)
            is AiGeneratorUiState.ScheduleResult -> selectedIndices.addAll(aiState.events.indices)
            is AiGeneratorUiState.GuideResult -> selectedIndices.addAll(aiState.items.indices)
            else -> Unit
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "AI 旅じたく提案",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${trip.destination} · ${TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AiAssistantMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = {
                            selectedMode = mode
                            onResetState()
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, AiAssistantMode.entries.size),
                        icon = {
                            Icon(
                                imageVector = when (mode) {
                                    AiAssistantMode.PACKING -> Icons.Rounded.Checklist
                                    AiAssistantMode.ITINERARY -> Icons.Rounded.Schedule
                                    AiAssistantMode.GUIDE -> Icons.Rounded.Explore
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.labelJa, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (selectedMode != AiAssistantMode.GUIDE) {
                Text(
                    text = "旅のスタイル",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TravelStylePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedStyle == preset,
                            onClick = { selectedStyle = preset },
                            label = { Text(preset.labelJa) }
                        )
                    }
                }

                OutlinedTextField(
                    value = extraRequest,
                    onValueChange = { if (it.length <= 120) extraRequest = it },
                    label = { Text("こだわり・補足（任意）") },
                    placeholder = {
                        Text(
                            if (selectedMode == AiAssistantMode.PACKING) "例：海で泳ぐ予定、カメラ持参、冬服メイン"
                            else "例：美術館を回りたい、夜は夜景スポットへ"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_extra_request_input")
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${trip.destination}の緊急連絡先、現地で使える定番フレーズ（読み方付き）、持ち込み・マナー、決済や電源プラグのコツをまとめて提案します。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Button(
                onClick = {
                    when (selectedMode) {
                        AiAssistantMode.PACKING -> onGeneratePacking(selectedStyle, extraRequest)
                        AiAssistantMode.ITINERARY -> onGenerateItinerary(selectedStyle, extraRequest)
                        AiAssistantMode.GUIDE -> onGenerateGuide()
                    }
                },
                enabled = aiState !is AiGeneratorUiState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_generate_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when (selectedMode) {
                        AiAssistantMode.PACKING -> "AIで持ち物を提案してもらう"
                        AiAssistantMode.ITINERARY -> "AIでモデル旅程を作成する"
                        AiAssistantMode.GUIDE -> "AIで現地ガイドを作成する"
                    }
                )
            }

            when (aiState) {
                is AiGeneratorUiState.Idle -> Unit
                is AiGeneratorUiState.Loading -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Text(aiState.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiGeneratorUiState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AiGeneratorUiState.PackingResult -> {
                    Text(
                        text = "提案された持ち物（${selectedIndices.size}/${aiState.items.size}件選択中）",
                        style = MaterialTheme.typography.titleSmall
                    )
                    aiState.items.forEachIndexed { idx, item ->
                        val checked = idx in selectedIndices
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIndices.remove(idx) else selectedIndices.add(idx)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedIndices.add(idx) else selectedIndices.remove(idx)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.name} ×${item.quantity}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${item.category.labelJa}${if (item.essential) " · 必須" else ""}${if (item.note.isNotBlank()) " / ${item.note}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val chosen = selectedIndices.sorted().mapNotNull { aiState.items.getOrNull(it) }
                            if (chosen.isNotEmpty()) onImportPacking(chosen)
                        },
                        enabled = selectedIndices.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_import_packing_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("選んだ${selectedIndices.size}件を持ち物リストに追加")
                    }
                }
                is AiGeneratorUiState.ScheduleResult -> {
                    Text(
                        text = "提案されたモデル旅程（${selectedIndices.size}/${aiState.events.size}件選択中）",
                        style = MaterialTheme.typography.titleSmall
                    )
                    aiState.events.forEachIndexed { idx, ev ->
                        val checked = idx in selectedIndices
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIndices.remove(idx) else selectedIndices.add(idx)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedIndices.add(idx) else selectedIndices.remove(idx)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${TravelDateUtils.formatShortMonthDay(ev.date)} ${ev.startTime}${ev.endTime?.let { "〜$it" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (ev.location.isNotBlank() || ev.memo.isNotBlank()) {
                                        Text(
                                            text = listOfNotNull(
                                                ev.location.takeIf { it.isNotBlank() },
                                                ev.memo.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val chosen = selectedIndices.sorted().mapNotNull { aiState.events.getOrNull(it) }
                            if (chosen.isNotEmpty()) onImportSchedule(chosen)
                        },
                        enabled = selectedIndices.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_import_schedule_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("選んだ${selectedIndices.size}件をタイムラインに追加")
                    }
                }
                is AiGeneratorUiState.GuideResult -> {
                    Text(
                        text = "提案された現地ガイド（${selectedIndices.size}/${aiState.items.size}件選択中）",
                        style = MaterialTheme.typography.titleSmall
                    )
                    aiState.items.forEachIndexed { idx, item ->
                        val checked = idx in selectedIndices
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIndices.remove(idx) else selectedIndices.add(idx)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedIndices.add(idx) else selectedIndices.remove(idx)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "[${item.kind.labelJa}] ${item.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.pronunciation.isNotBlank()) {
                                        Text(
                                            text = "読み：${item.pronunciation}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val chosen = selectedIndices.sorted().mapNotNull { aiState.items.getOrNull(it) }
                            if (chosen.isNotEmpty()) onImportGuide(chosen)
                        },
                        enabled = selectedIndices.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_import_guide_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("選んだ${selectedIndices.size}件を現地ガイドに保存")
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            ) {
                Text("閉じる")
            }
        }
    }
}
