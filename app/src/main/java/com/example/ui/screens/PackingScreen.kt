package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Wallet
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PackingCategory
import com.example.data.PackingItem
import com.example.data.PackingPresetPack
import com.example.data.TravelPresets
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState

@Composable
fun PackingScreen(
    packingState: UiState<List<PackingItem>>,
    selectedCategory: PackingCategory?,
    showUnpackedOnly: Boolean,
    onSelectCategory: (PackingCategory?) -> Unit,
    onToggleUnpackedOnly: () -> Unit,
    onTogglePrepared: (PackingItem) -> Unit,
    onToggleItem: (PackingItem) -> Unit,
    onAdjustQuantity: (PackingItem, Int) -> Unit,
    onEditItem: (PackingItem) -> Unit,
    onDeleteItem: (PackingItem) -> Unit,
    onOpenAddItem: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenAiPacking: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (packingState) {
        is UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = packingState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
        is UiState.Success -> {
            val allItems = packingState.data
            val preparedCount = allItems.count { it.prepared }
            val packedCount = allItems.count { it.packed }
            val totalCount = allItems.size
            val preparedProgress = if (totalCount == 0) 0f else preparedCount.toFloat() / totalCount.toFloat()
            val packedProgress = if (totalCount == 0) 0f else packedCount.toFloat() / totalCount.toFloat()
            val animatedPreparedProgress by animateFloatAsState(
                targetValue = preparedProgress,
                animationSpec = spring(stiffness = 300f),
                label = "preparedProgress"
            )
            val animatedPackedProgress by animateFloatAsState(
                targetValue = packedProgress,
                animationSpec = spring(stiffness = 300f),
                label = "packingProgress"
            )

            val filteredItems = remember(allItems, selectedCategory, showUnpackedOnly) {
                allItems.filter { item ->
                    val matchesCategory = selectedCategory == null || item.resolvedCategory == selectedCategory
                    val matchesIncomplete = !showUnpackedOnly || !item.isFullyDone
                    matchesCategory && matchesIncomplete
                }
            }
            val grouped = remember(filteredItems) {
                filteredItems.groupBy { it.resolvedCategory }.toSortedMap(compareBy { it.ordinal })
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Packing readiness summary card
                item(key = "packing_summary") {
                    PackingSummaryCard(
                        preparedCount = preparedCount,
                        packedCount = packedCount,
                        totalCount = totalCount,
                        preparedProgress = animatedPreparedProgress,
                        packedProgress = animatedPackedProgress,
                        onOpenPresets = onOpenPresets,
                        onOpenAiPacking = onOpenAiPacking
                    )
                }

                // Category filter strip
                item(key = "packing_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("すべて ($totalCount)") },
                            modifier = Modifier.testTag("filter_category_all")
                        )
                        FilterChip(
                            selected = showUnpackedOnly,
                            onClick = onToggleUnpackedOnly,
                            label = { Text("未完了のみ") },
                            modifier = Modifier.testTag("filter_unpacked_only")
                        )
                        PackingCategory.entries.forEach { category ->
                            val count = allItems.count { it.resolvedCategory == category }
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    onSelectCategory(if (selectedCategory == category) null else category)
                                },
                                label = { Text("${category.labelJa} ($count)") },
                                modifier = Modifier.testTag("filter_category_${category.name.lowercase()}")
                            )
                        }
                    }
                }

                if (allItems.isEmpty()) {
                    item(key = "packing_empty") {
                        PackingEmptyState(
                            onAddCustom = onOpenAddItem,
                            onOpenPresets = onOpenPresets,
                            onOpenAiPacking = onOpenAiPacking
                        )
                    }
                } else if (filteredItems.isEmpty()) {
                    item(key = "packing_filtered_empty") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (showUnpackedOnly) "表示中の持ち物はすべて準備・荷入れ完了です！" else "該当する持ち物がありません",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                    grouped.forEach { (category, categoryItems) ->
                        item(key = "header_${category.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = category.icon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = category.labelJa,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                val catPrepared = categoryItems.count { it.prepared }
                                val catPacked = categoryItems.count { it.packed }
                                Text(
                                    text = "準備 $catPrepared/${categoryItems.size} ・ 荷入れ $catPacked/${categoryItems.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = OutfitDisplayFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(
                            items = categoryItems,
                            key = { it.id }
                        ) { item ->
                            PackingItemCard(
                                item = item,
                                onTogglePrepared = { onTogglePrepared(item) },
                                onTogglePacked = { onToggleItem(item) },
                                onAdjustQuantity = { delta -> onAdjustQuantity(item, delta) },
                                onClick = { onEditItem(item) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackingSummaryCard(
    preparedCount: Int,
    packedCount: Int,
    totalCount: Int,
    preparedProgress: Float,
    packedProgress: Float,
    onOpenPresets: () -> Unit,
    onOpenAiPacking: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(62.dp)) {
                    CircularProgressIndicator(
                        progress = { packedProgress },
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 6.dp,
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        color = if (packedProgress >= 1f && totalCount > 0) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = "${(packedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = OutfitDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (totalCount > 0 && packedCount == totalCount && preparedCount == totalCount) {
                            "準備・荷入れ完了！"
                        } else {
                            "パッキング進捗"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    // 準備 progress row
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "① 準備",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "$preparedCount / $totalCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = OutfitDisplayFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { preparedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    // 荷入れ progress row
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "② 荷入れ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "$packedCount / $totalCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = OutfitDisplayFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { packedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenAiPacking,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("open_ai_packing_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("AI提案", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenPresets,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("open_packing_presets_button")
                ) {
                    Text("定番セット", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PackingItemCard(
    item: PackingItem,
    onTogglePrepared: () -> Unit,
    onTogglePacked: () -> Unit,
    onAdjustQuantity: (Int) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val fullyDone = item.isFullyDone
    val containerColor by animateColorAsState(
        targetValue = if (fullyDone) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "packingCardBg"
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (fullyDone) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("packing_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
        ) {
            // Top Row: Item name + badges + delete icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (fullyDone) FontWeight.Normal else FontWeight.Medium,
                            color = if (fullyDone) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textDecoration = if (fullyDone) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.essential) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "必須",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (item.assigneeName.isNotBlank() || item.note.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.assigneeName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "担当:${item.assigneeName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (item.note.isNotBlank()) {
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("packing_delete_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Bottom Row: Dual checkboxes (準備 & 荷入れ) + Quantity stepper (all >= 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PackingStageCheckPill(
                        label = "準備",
                        checked = item.prepared,
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeCheckColor = MaterialTheme.colorScheme.primary,
                        activeOnCheckColor = MaterialTheme.colorScheme.onPrimary,
                        activeTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onTogglePrepared,
                        testTag = "packing_prepared_toggle_${item.id}"
                    )
                    PackingStageCheckPill(
                        label = "荷入れ",
                        checked = item.packed,
                        activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        activeCheckColor = MaterialTheme.colorScheme.tertiary,
                        activeOnCheckColor = MaterialTheme.colorScheme.onTertiary,
                        activeTextColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onTogglePacked,
                        testTag = "packing_packed_toggle_${item.id}"
                    )
                }

                // Quantity controls (full 48dp IconButton targets)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onAdjustQuantity(-1) },
                        enabled = item.quantityInt > 1,
                        modifier = Modifier.testTag("qty_minus_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_decrease_qty),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "×${item.quantityInt}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = OutfitDisplayFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { onAdjustQuantity(1) },
                        enabled = item.quantityInt < 99,
                        modifier = Modifier.testTag("qty_plus_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_increase_qty),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PackingStageCheckPill(
    label: String,
    checked: Boolean,
    activeContainerColor: androidx.compose.ui.graphics.Color,
    activeCheckColor: androidx.compose.ui.graphics.Color,
    activeOnCheckColor: androidx.compose.ui.graphics.Color,
    activeTextColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (checked) activeContainerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (checked) 1.5.dp else 1.dp,
            color = if (checked) activeCheckColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier.size(20.dp),
                shape = RoundedCornerShape(6.dp),
                color = if (checked) activeCheckColor else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.8.dp,
                    color = if (checked) activeCheckColor else MaterialTheme.colorScheme.outline
                )
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "${label}完了",
                            tint = activeOnCheckColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                color = if (checked) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PackingEmptyState(
    onAddCustom: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenAiPacking: () -> Unit
) {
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
            Image(
                painter = painterResource(id = R.drawable.img_empty_suitcase_1797870968795),
                contentDescription = stringResource(R.string.cd_empty_suitcase),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "まだ持ち物が登録されていません",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "AIに目的地向けの持ち物を提案してもらうか、定番セットから追加しましょう。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenAiPacking,
                    modifier = Modifier.testTag("empty_ai_packing_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AIで提案")
                }
                OutlinedButton(
                    onClick = onOpenPresets,
                    modifier = Modifier.testTag("empty_open_presets_button")
                ) {
                    Text("定番セット")
                }
                OutlinedButton(
                    onClick = onAddCustom,
                    modifier = Modifier.testTag("empty_add_packing_button")
                ) {
                    Text("手動追加")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackingItemEditorSheet(
    initialItem: PackingItem?,
    memberSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, category: PackingCategory, quantity: Int, essential: Boolean, assigneeName: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initialItem) { mutableStateOf(initialItem?.name ?: "") }
    var category by remember(initialItem) { mutableStateOf(initialItem?.resolvedCategory ?: PackingCategory.ESSENTIALS) }
    var quantity by remember(initialItem) { mutableIntStateOf(initialItem?.quantityInt ?: 1) }
    var essential by remember(initialItem) { mutableStateOf(initialItem?.essential ?: false) }
    var assigneeName by remember(initialItem) { mutableStateOf(initialItem?.assigneeName ?: "") }
    var note by remember(initialItem) { mutableStateOf(initialItem?.note ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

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
            Text(
                text = if (initialItem == null) "持ち物を追加" else "持ち物を編集",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 80) name = it; validationError = null },
                label = { Text("アイテム名 *") },
                placeholder = { Text("例：モバイルバッテリー、パスポート") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("packing_name_input")
            )

            Text(
                text = "カテゴリ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PackingCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(cat.labelJa) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("数量", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (quantity > 1) quantity-- },
                        enabled = quantity > 1
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_qty))
                    }
                    Text(
                        text = quantity.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = OutfitDisplayFamily,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    IconButton(
                        onClick = { if (quantity < 99) quantity++ },
                        enabled = quantity < 99
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_increase_qty))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("必須アイテムとしてマーク", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = essential,
                    onCheckedChange = { essential = it },
                    modifier = Modifier.testTag("packing_essential_switch")
                )
            }

            OutlinedTextField(
                value = assigneeName,
                onValueChange = { if (it.length <= 40) assigneeName = it },
                label = { Text("担当者（任意・共有旅行向け）") },
                placeholder = { Text("例：全員、太郎、花子") },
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
                placeholder = { Text("例：手荷物に入れる、充電を忘れずに") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("packing_note_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            validationError = "アイテム名を入力してください"
                        } else {
                            onSave(name.trim(), category, quantity, essential, assigneeName.trim(), note.trim())
                        }
                    },
                    modifier = Modifier.testTag("packing_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackingPresetSheet(
    onDismiss: () -> Unit,
    onSelectPack: (PackingPresetPack) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "定番の持ち物セットから追加",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "すでに登録済みのアイテムは重複せず、未登録のものだけ追加されます。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TravelPresets.packingPacks.forEach { pack ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPack(pack) }
                        .testTag("preset_pack_${pack.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pack.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = pack.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun PackingCategory.icon(): ImageVector = when (this) {
    PackingCategory.ESSENTIALS -> Icons.Rounded.Wallet
    PackingCategory.CLOTHING -> Icons.Rounded.Checkroom
    PackingCategory.GADGETS -> Icons.Rounded.Devices
    PackingCategory.TOILETRIES -> Icons.Rounded.MedicalServices
    PackingCategory.OTHER -> Icons.Rounded.Inventory2
}
