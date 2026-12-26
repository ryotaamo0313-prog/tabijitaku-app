package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Attractions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CaliforniaParkId
import com.example.data.CaliforniaParkSpot
import com.example.data.CaliforniaParksCatalog
import com.example.data.CaliforniaStrategyCard
import com.example.data.ParkPlanItem
import com.example.data.ParkPlanStatus
import com.example.data.ParkSpotCategory
import com.example.data.Trip
import com.example.viewmodel.UiState

private enum class ParkHubMode(val labelJa: String) {
    PARKS("3パーク攻略"),
    STRATEGY("移動・パス・準備")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaliforniaParksScreen(
    trip: Trip,
    parkPlansState: UiState<List<ParkPlanItem>>,
    onCycleSpotStatus: (CaliforniaParkSpot, ParkPlanStatus) -> Unit,
    onAddSpotToTimeline: (CaliforniaParkSpot) -> Unit,
    onShowSpotOnMap: (CaliforniaParkSpot) -> Unit,
    onShowParkOnMap: (CaliforniaParkId) -> Unit,
    onAskAi: (String) -> Unit,
    onAddCaliforniaStarterBundle: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hubMode by remember { mutableStateOf(ParkHubMode.PARKS) }
    var selectedPark by remember { mutableStateOf(CaliforniaParkId.DLR) }
    var selectedCategory by remember { mutableStateOf<ParkSpotCategory?>(null) }
    var mustOnly by remember { mutableStateOf(false) }

    val planMap: Map<String, ParkPlanItem> = remember(parkPlansState) {
        (parkPlansState as? UiState.Success)?.data?.associateBy { it.spotId }.orEmpty()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Mode Switcher: 3-Park Guide vs Transit & Strategy
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ParkHubMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = hubMode == mode,
                    onClick = { hubMode = mode },
                    shape = SegmentedButtonDefaults.itemShape(idx, ParkHubMode.entries.size),
                    modifier = Modifier.testTag("parks_hub_mode_${mode.name.lowercase()}")
                ) {
                    Text(mode.labelJa)
                }
            }
        }

        when (hubMode) {
            ParkHubMode.PARKS -> {
                // 3-Park Selector Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaliforniaParkId.entries.forEach { park ->
                        val parkSpots = CaliforniaParksCatalog.spotsFor(park)
                        val mustCount = parkSpots.count { planMap[it.id]?.resolvedStatus == ParkPlanStatus.MUST }
                        val doneCount = parkSpots.count { planMap[it.id]?.resolvedStatus == ParkPlanStatus.DONE }
                        val isSelected = selectedPark == park
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) park.accentColor else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 0.dp else 1.dp,
                                color = park.accentColor.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedPark = park }
                                .testTag("park_selector_${park.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = park.shortLabelJa,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${park.cityLabel} · ★$mustCount ✓$doneCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (parkPlansState is UiState.Loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val allParkSpots = remember(selectedPark) { CaliforniaParksCatalog.spotsFor(selectedPark) }
                    val filteredSpots = remember(allParkSpots, selectedCategory, mustOnly, planMap) {
                        allParkSpots.filter { spot ->
                            val matchesCat = selectedCategory == null || spot.category == selectedCategory
                            val status = planMap[spot.id]?.resolvedStatus ?: ParkPlanStatus.NONE
                            val matchesMust = !mustOnly || status == ParkPlanStatus.MUST || status == ParkPlanStatus.WANT
                            matchesCat && matchesMust
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "park_banner_${selectedPark.name}") {
                            ParkHeroSummaryCard(
                                park = selectedPark,
                                onOpenMap = { onShowParkOnMap(selectedPark) },
                                onAskAi = {
                                    onAskAi("${selectedPark.fullNameJa}の開園直後の動き方、おすすめアトラクション順、待ち時間対策を詳しく教えてください。")
                                }
                            )
                        }

                        item(key = "park_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("すべて (${allParkSpots.size})") }
                                )
                                ParkSpotCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                        label = { Text(cat.labelJa) }
                                    )
                                }
                                FilterChip(
                                    selected = mustOnly,
                                    onClick = { mustOnly = !mustOnly },
                                    label = { Text("行きたいのみ") }
                                )
                            }
                        }

                        items(filteredSpots, key = { it.id }) { spot ->
                            val status = planMap[spot.id]?.resolvedStatus ?: ParkPlanStatus.NONE
                            ParkSpotCard(
                                spot = spot,
                                status = status,
                                onCycleStatus = { onCycleSpotStatus(spot, status.nextCycle()) },
                                onAddToTimeline = { onAddSpotToTimeline(spot) },
                                onShowOnMap = { onShowSpotOnMap(spot) },
                                onAskAi = {
                                    onAskAi("「${spot.titleJa}（${spot.parkId.shortLabelJa}）」の攻略法・ベストな時間帯・パスの必要性を教えてください。")
                                }
                            )
                        }
                    }
                }
            }

            ParkHubMode.STRATEGY -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // One-tap California 3-Park Prep Starter Bundle
                    item(key = "california_starter_card") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Luggage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "カリフォルニア3パーク準備セット",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "ESTA確認・Disney/Universal公式アプリ紐付け・Uber設定などの出発前タスク（6件）と、マイ水筒・大容量バッテリー・夜の羽織もの等の必需品（7件）をワンタップで一括登録できます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onAddCaliforniaStarterBundle,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parks_add_starter_bundle_button")
                                ) {
                                    Text("持ち物＆出発前タスクに一括追加")
                                }
                            }
                        }
                    }

                    items(CaliforniaParksCatalog.strategyCards, key = { it.id }) { card ->
                        StrategyGuideCard(
                            card = card,
                            onAskAi = { onAskAi(card.aiPrompt) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkHeroSummaryCard(
    park: CaliforniaParkId,
    onOpenMap: () -> Unit,
    onAskAi: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = park.accentColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(park.accentColor, park.accentColor.copy(alpha = 0.82f))
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.2f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ConfirmationNumber,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = park.passSystemName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = park.fullNameJa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = park.quickSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenMap,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = park.accentColor
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("park_hero_map_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("マップで見る")
                    }
                    Button(
                        onClick = onAskAi,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("park_hero_ai_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("攻略をAI相談")
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkSpotCard(
    spot: CaliforniaParkSpot,
    status: ParkPlanStatus,
    onCycleStatus: () -> Unit,
    onAddToTimeline: () -> Unit,
    onShowOnMap: () -> Unit,
    onAskAi: () -> Unit
) {
    val statusBg = when (status) {
        ParkPlanStatus.MUST -> Color(0xFFFFF0D9)
        ParkPlanStatus.WANT -> MaterialTheme.colorScheme.secondaryContainer
        ParkPlanStatus.DONE -> Color(0xFFE0F4EC)
        ParkPlanStatus.NONE -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusFg = when (status) {
        ParkPlanStatus.MUST -> Color(0xFFB55A00)
        ParkPlanStatus.WANT -> MaterialTheme.colorScheme.onSecondaryContainer
        ParkPlanStatus.DONE -> Color(0xFF0E6F4E)
        ParkPlanStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusIcon = when (status) {
        ParkPlanStatus.MUST -> Icons.Rounded.Star
        ParkPlanStatus.WANT -> Icons.Rounded.Favorite
        ParkPlanStatus.DONE -> Icons.Rounded.CheckCircle
        ParkPlanStatus.NONE -> Icons.Rounded.RadioButtonUnchecked
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (status == ParkPlanStatus.MUST) 1.5.dp else 1.dp,
            color = if (status == ParkPlanStatus.MUST) spot.parkId.accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("park_spot_card_${spot.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (spot.category) {
                                ParkSpotCategory.RIDE -> Icons.Rounded.Attractions
                                ParkSpotCategory.SHOW -> Icons.Rounded.TheaterComedy
                                ParkSpotCategory.FOOD -> Icons.Rounded.Restaurant
                            },
                            contentDescription = null,
                            tint = spot.parkId.accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${spot.landJa} · ${spot.heightInfo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = spot.titleJa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = spot.titleEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Tap-to-cycle status pill (minimum 48dp touch height via clickable container)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCycleStatus)
                        .testTag("park_spot_status_${spot.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = "ステータス切替",
                            tint = statusFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (status == ParkPlanStatus.NONE) "マーク" else status.labelJa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = spot.parkId.accentColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = spot.passTag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = spot.parkId.accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Text(
                text = spot.tipJa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onShowOnMap,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("マップ", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onAddToTimeline,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("旅程へ", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onAskAi,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI相談", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StrategyGuideCard(
    card: CaliforniaStrategyCard,
    onAskAi: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = card.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = card.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            card.bulletPoints.forEach { point ->
                Text(
                    text = "・$point",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = onAskAi,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("このテーマをAIコンシェルジュに詳しく相談")
            }
        }
    }
}
