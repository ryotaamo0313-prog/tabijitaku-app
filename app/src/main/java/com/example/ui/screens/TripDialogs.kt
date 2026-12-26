package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TravelCurrencyUtils
import com.example.data.TravelDateUtils
import com.example.data.TravelTimeZoneUtils
import com.example.data.Trip
import com.example.data.TripThemeColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditorSheet(
    initialTrip: Trip?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        themeColor: TripThemeColor,
        timeZoneId: String,
        currencyCode: String,
        budgetJpy: Long,
        notes: String,
        includeStarterPacking: Boolean,
        includeStarterTasks: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultStart = remember { TravelDateUtils.addDays(TravelDateUtils.todayIso(), 14) }
    val defaultEnd = remember { TravelDateUtils.addDays(defaultStart, 2) }

    var title by remember(initialTrip) { mutableStateOf(initialTrip?.title ?: "") }
    var destination by remember(initialTrip) { mutableStateOf(initialTrip?.destination ?: "") }
    var startDate by remember(initialTrip) { mutableStateOf(initialTrip?.startDate ?: defaultStart) }
    var endDate by remember(initialTrip) { mutableStateOf(initialTrip?.endDate ?: defaultEnd) }
    var themeColor by remember(initialTrip) { mutableStateOf(initialTrip?.resolvedTheme ?: TripThemeColor.TEAL) }
    var timeZoneId by remember(initialTrip) { mutableStateOf(initialTrip?.resolvedTimeZoneId ?: TravelTimeZoneUtils.JST_ID) }
    var currencyCode by remember(initialTrip) { mutableStateOf(initialTrip?.resolvedCurrency?.code ?: "JPY") }
    var budgetText by remember(initialTrip) {
        mutableStateOf(if ((initialTrip?.budgetJpy ?: 0L) > 0L) initialTrip?.budgetJpy.toString() else "")
    }
    var notes by remember(initialTrip) { mutableStateOf(initialTrip?.notes ?: "") }
    var includeStarterPacking by remember(initialTrip) { mutableStateOf(initialTrip == null) }
    var includeStarterTasks by remember(initialTrip) { mutableStateOf(initialTrip == null) }

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var pickingTimeZone by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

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
                text = if (initialTrip == null) "新しい旅行を作成" else "旅行プランを編集",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it; errorText = null },
                label = { Text("旅行タイトル *") },
                placeholder = { Text("例：京都・奈良 冬の2泊3日") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_title_input")
            )

            OutlinedTextField(
                value = destination,
                onValueChange = { if (it.length <= 60) destination = it; errorText = null },
                label = { Text("行き先・エリア *") },
                placeholder = { Text("例：京都府・奈良県") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_destination_input")
            )

            // Start & End date pickers
            Text(
                text = "日程",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DateSelectCard(
                    label = "出発日",
                    formattedDate = TravelDateUtils.formatShortMonthDay(startDate),
                    onClick = { pickingStartDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("trip_start_date_button")
                )
                DateSelectCard(
                    label = "帰着日",
                    formattedDate = TravelDateUtils.formatShortMonthDay(endDate),
                    onClick = { pickingEndDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("trip_end_date_button")
                )
            }

            // Destination timezone selector
            Text(
                text = "現地タイムゾーン（時差設定）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { pickingTimeZone = true }
                    .testTag("trip_timezone_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = TravelTimeZoneUtils.labelForTimeZone(timeZoneId),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = TravelTimeZoneUtils.formatDiffFromJstJa(timeZoneId, startDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "変更",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Destination currency & optional budget
            Text(
                text = "現地通貨・総予算（任意）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TravelCurrencyUtils.supportedCurrencies.forEach { opt ->
                    FilterChip(
                        selected = currencyCode == opt.code,
                        onClick = { currencyCode = opt.code },
                        label = { Text("${opt.code} (${opt.symbol})") }
                    )
                }
            }
            OutlinedTextField(
                value = budgetText,
                onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) budgetText = it },
                label = { Text("総予算（日本円・任意）") },
                placeholder = { Text("例：150000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                prefix = { Text("¥") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_budget_input")
            )

            // Theme color selector
            Text(
                text = "テーマカラー",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TripThemeColor.entries.forEach { swatch ->
                    val isSelected = themeColor == swatch
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { themeColor = swatch }
                            .testTag("trip_color_${swatch.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch.accent)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.labelJa,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("旅行メモ・予約控え（任意）") },
                placeholder = { Text("例：航空会社・ホテル名・集合場所など") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_notes_input")
            )

            if (initialTrip == null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeStarterPacking = !includeStarterPacking }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = includeStarterPacking,
                                onCheckedChange = { includeStarterPacking = it }
                            )
                            Text(
                                text = "基本の持ち物セット（10点）を自動で用意する",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeStarterTasks = !includeStarterTasks }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = includeStarterTasks,
                                onCheckedChange = { includeStarterTasks = it }
                            )
                            Text(
                                text = "出発前の定番タスク（6件）を自動で用意する",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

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
                        when {
                            title.trim().isEmpty() -> errorText = "旅行タイトルを入力してください"
                            destination.trim().isEmpty() -> errorText = "行き先を入力してください"
                            endDate < startDate -> errorText = "帰着日は出発日以降を選んでください"
                            else -> onSave(
                                title.trim(),
                                destination.trim(),
                                startDate,
                                endDate,
                                themeColor,
                                timeZoneId,
                                currencyCode,
                                budgetText.toLongOrNull() ?: 0L,
                                notes.trim(),
                                includeStarterPacking,
                                includeStarterTasks
                            )
                        }
                    },
                    modifier = Modifier.testTag("trip_save_button")
                ) {
                    Text(
                        text = if (initialTrip == null) stringResource(R.string.action_create)
                        else stringResource(R.string.action_save)
                    )
                }
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(startDate)
        )
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = TravelDateUtils.millisToIsoUtc(millis)
                            startDate = picked
                            if (endDate < picked) {
                                endDate = picked
                            }
                        }
                        pickingStartDate = false
                    }
                ) { Text("決定") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("キャンセル") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(endDate)
        )
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = TravelDateUtils.millisToIsoUtc(millis)
                            endDate = picked
                            if (picked < startDate) {
                                startDate = picked
                            }
                        }
                        pickingEndDate = false
                    }
                ) { Text("決定") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("キャンセル") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingTimeZone) {
        TimeZonePickerSheet(
            selectedTimeZoneId = timeZoneId,
            referenceDateIso = startDate,
            onSelectTimeZone = { pickedTz ->
                timeZoneId = pickedTz
                if (initialTrip == null) {
                    currencyCode = TravelCurrencyUtils.inferCurrencyForTimeZone(pickedTz).code
                }
            },
            onDismiss = { pickingTimeZone = false }
        )
    }
}

@Composable
private fun DateSelectCard(
    label: String,
    formattedDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSwitcherSheet(
    trips: List<Trip>,
    activeTripId: String?,
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    onSelectTrip: (Trip) -> Unit,
    onCreateTrip: () -> Unit,
    onEditTrip: (Trip) -> Unit,
    onDeleteTrip: (Trip) -> Unit,
    onJoinByInviteCode: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tripPendingDelete by remember { mutableStateOf<Trip?>(null) }
    var inviteCodeInput by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "旅行プラン一覧",
                    style = MaterialTheme.typography.titleLarge
                )
                Button(
                    onClick = {
                        onDismiss()
                        onCreateTrip()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("switcher_new_trip_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("新規作成")
                }
            }

            if (trips.isEmpty()) {
                Text(
                    text = "まだ旅行プランがありません。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                trips.forEach { trip ->
                    val isSelected = trip.id == activeTripId
                    val isOwner = trip.ownerUid == currentUserId || trip.ownerUid.isBlank()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectTrip(trip)
                                onDismiss()
                            }
                            .testTag("trip_switcher_item_${trip.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(trip.resolvedTheme.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FlightTakeoff,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = trip.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (trip.isShared) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Group,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = "${trip.memberUids.size}人",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "${trip.destination} · ${TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onEditTrip(trip)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_trip),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (isOwner) {
                                IconButton(
                                    onClick = { tripPendingDelete = trip }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_item),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Join shared trip by invite code
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "招待コードで共有旅行に参加",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inviteCodeInput,
                    onValueChange = { if (it.length <= 12) inviteCodeInput = it.uppercase() },
                    placeholder = { Text("例：A2B4C6D8") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("switcher_join_code_input")
                )
                Button(
                    onClick = {
                        val cleaned = inviteCodeInput.trim()
                        if (cleaned.isNotEmpty()) {
                            onJoinByInviteCode(cleaned)
                            inviteCodeInput = ""
                            onDismiss()
                        }
                    },
                    enabled = inviteCodeInput.trim().length >= 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("switcher_join_code_button")
                ) {
                    Text("参加")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Account section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Googleアカウント",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }

    tripPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { tripPendingDelete = null },
            title = { Text("旅行を削除しますか？") },
            text = {
                Text("「${target.title}」と、その持ち物・旅程タイムライン・準備タスクがすべて削除されます。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        tripPendingDelete = null
                        onDeleteTrip(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { tripPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
