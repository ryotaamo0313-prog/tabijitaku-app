package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookingItem
import com.example.data.ResolvedScheduleTimes
import com.example.data.ScheduleCategory
import com.example.data.ScheduleEvent
import com.example.data.ScheduleTimeZoneMode
import com.example.data.TimelineClockView
import com.example.data.TravelDateUtils
import com.example.data.TravelTimeZoneUtils
import com.example.data.Trip
import com.example.ui.theme.CatHotel
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState

@Composable
fun TimelineScreen(
    trip: Trip,
    scheduleState: UiState<List<ScheduleEvent>>,
    selectedDate: String?,
    clockView: TimelineClockView,
    onSelectDate: (String) -> Unit,
    onSelectClockView: (TimelineClockView) -> Unit,
    onOpenTimeZonePicker: () -> Unit,
    onAddEventForDate: (String) -> Unit,
    onEditEvent: (ScheduleEvent) -> Unit,
    onDeleteEvent: (ScheduleEvent) -> Unit,
    bookingsState: UiState<List<BookingItem>> = UiState.Success(emptyList()),
    onAddHotelForDate: (String) -> Unit = {},
    onEditHotelBooking: (BookingItem) -> Unit = {},
    onDeleteHotelBooking: (BookingItem) -> Unit = {},
    onOpenAiItinerary: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tripTzId = trip.resolvedTimeZoneId
    val hasTimeDiff = remember(tripTzId, trip.startDate) {
        TravelTimeZoneUtils.hasTimeDifferenceFromJst(tripTzId, trip.startDate)
    }
    val localCityShort = remember(tripTzId) {
        TravelTimeZoneUtils.shortCityLabel(tripTzId)
    }

    when (scheduleState) {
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
                        text = scheduleState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
        is UiState.Success -> {
            var showHotelCalendarSheet by remember { mutableStateOf(false) }
            val allEvents = scheduleState.data
            val resolvedEvents = remember(allEvents, tripTzId) {
                allEvents.map { TravelTimeZoneUtils.resolveScheduleTimes(it, tripTzId) }
            }
            val hotelBookings = remember(bookingsState) {
                HotelCalendarUtils.hotelBookingsFrom((bookingsState as? UiState.Success)?.data.orEmpty())
            }

            // Group by active calendar basis: JST when viewing in JST mode, otherwise Destination Local date
            val isJstCalendar = hasTimeDiff && clockView == TimelineClockView.JST
            val eventsByDate = remember(resolvedEvents, isJstCalendar) {
                resolvedEvents.groupBy { if (isJstCalendar) it.jstDateIso else it.localDateIso }
            }
            val tripDates = remember(trip.startDate, trip.endDate, eventsByDate, hotelBookings) {
                val baseRange = TravelDateUtils.generateDateRange(trip.startDate, trip.endDate)
                val extraDates = eventsByDate.keys.filter { it.isNotBlank() }
                val hotelDates = HotelCalendarUtils.allCoveredDates(hotelBookings)
                (baseRange + extraDates + hotelDates).distinct().sorted()
            }
            val effectiveDate = remember(selectedDate, tripDates) {
                if (selectedDate != null && selectedDate in tripDates) {
                    selectedDate
                } else {
                    tripDates.firstOrNull() ?: trip.startDate
                }
            }

            LaunchedEffect(effectiveDate) {
                if (selectedDate != effectiveDate && effectiveDate.isNotBlank()) {
                    onSelectDate(effectiveDate)
                }
            }

            val dayEvents = remember(eventsByDate, effectiveDate) {
                eventsByDate[effectiveDate].orEmpty().sortedBy { it.startEpochMillis }
            }
            val stayingHotels = remember(hotelBookings, effectiveDate) {
                HotelCalendarUtils.hotelsStayingOn(hotelBookings, effectiveDate)
            }
            val checkingOutHotels = remember(hotelBookings, effectiveDate) {
                HotelCalendarUtils.hotelsCheckingOutOn(hotelBookings, effectiveDate)
            }

            Column(modifier = modifier.fillMaxSize()) {
                // Timezone, hotel calendar & JST/Local display mode bar
                TimelineTimeZoneBar(
                    tripTzId = tripTzId,
                    referenceDateIso = effectiveDate,
                    localCityShort = localCityShort,
                    hasTimeDiff = hasTimeDiff,
                    clockView = clockView,
                    hotelCount = hotelBookings.size,
                    onSelectClockView = onSelectClockView,
                    onOpenTimeZonePicker = onOpenTimeZonePicker,
                    onOpenHotelCalendar = { showHotelCalendarSheet = true },
                    onOpenAiItinerary = onOpenAiItinerary
                )

                // Horizontal day strip selector
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = tripDates,
                        key = { _, date -> date }
                    ) { index, date ->
                        val isSelected = date == effectiveDate
                        val dayCount = eventsByDate[date]?.size ?: 0
                        val hasHotel = HotelCalendarUtils.hotelsStayingOn(hotelBookings, date).isNotEmpty()
                        val dayNumber = TravelDateUtils.daysBetween(trip.startDate, date) + 1
                        val dayTag = when {
                            isJstCalendar -> "日本"
                            dayNumber >= 1 -> "DAY $dayNumber"
                            else -> "予定日"
                        }

                        DateChipPill(
                            dayTag = dayTag,
                            dateLabel = TravelDateUtils.formatShortMonthDay(date),
                            eventCount = dayCount,
                            hasHotel = hasHotel,
                            selected = isSelected,
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.testTag("timeline_day_chip_$index")
                        )
                    }
                }

                // Selected day summary header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = TravelDateUtils.formatFullJapaneseDate(effectiveDate),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (hasTimeDiff) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isJstCalendar) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                ) {
                                    Text(
                                        text = if (isJstCalendar) "日本日付" else "現地日付",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isJstCalendar) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (dayEvents.isEmpty()) "予定はまだ登録されていません" else "${dayEvents.size}件のスケジュール",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onAddEventForDate(effectiveDate) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("timeline_quick_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("予定を追加", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (dayEvents.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DailyStayHotelSection(
                            dateIso = effectiveDate,
                            stayingHotels = stayingHotels,
                            checkingOutHotels = checkingOutHotels,
                            onAddHotel = { onAddHotelForDate(effectiveDate) },
                            onEditHotel = onEditHotelBooking,
                            onDeleteHotel = onDeleteHotelBooking,
                            onOpenMap = { openLocationInMaps(context, it) }
                        )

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
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "${TravelDateUtils.formatShortMonthDay(effectiveDate)} のタイムライン",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "移動・観光・食事・ホテルなど、現地時間または日本時間で登録して1日の流れを整理しましょう。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onAddEventForDate(effectiveDate) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("timeline_empty_add_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("予定を入力")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenAiItinerary,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("timeline_empty_ai_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("AIで旅程提案")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp)
                    ) {
                        item(key = "daily_stay_hotel") {
                            DailyStayHotelSection(
                                dateIso = effectiveDate,
                                stayingHotels = stayingHotels,
                                checkingOutHotels = checkingOutHotels,
                                onAddHotel = { onAddHotelForDate(effectiveDate) },
                                onEditHotel = onEditHotelBooking,
                                onDeleteHotel = onDeleteHotelBooking,
                                onOpenMap = { openLocationInMaps(context, it) },
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                        itemsIndexed(
                            items = dayEvents,
                            key = { _, resolved -> resolved.event.id }
                        ) { index, resolved ->
                            TimelineEventRow(
                                resolved = resolved,
                                hasTimeDiff = hasTimeDiff,
                                localCityShort = localCityShort,
                                clockView = clockView,
                                isFirst = index == 0,
                                isLast = index == dayEvents.lastIndex,
                                onClick = { onEditEvent(resolved.event) },
                                onOpenMap = { openLocationInMaps(context, resolved.event.location) },
                                onDelete = { onDeleteEvent(resolved.event) }
                            )
                        }
                    }
                }
            }

            if (showHotelCalendarSheet) {
                TripHotelCalendarSheet(
                    tripStartDate = trip.startDate,
                    tripDates = tripDates,
                    selectedDate = effectiveDate,
                    eventCountByDate = eventsByDate.mapValues { it.value.size },
                    hotelBookings = hotelBookings,
                    onSelectDate = onSelectDate,
                    onAddHotelForDate = onAddHotelForDate,
                    onEditHotel = onEditHotelBooking,
                    onDismiss = { showHotelCalendarSheet = false }
                )
            }
        }
    }
}

@Composable
private fun TimelineTimeZoneBar(
    tripTzId: String,
    referenceDateIso: String,
    localCityShort: String,
    hasTimeDiff: Boolean,
    clockView: TimelineClockView,
    hotelCount: Int,
    onSelectClockView: (TimelineClockView) -> Unit,
    onOpenTimeZonePicker: () -> Unit,
    onOpenHotelCalendar: () -> Unit,
    onOpenAiItinerary: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CatHotel.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, CatHotel.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenHotelCalendar)
                .testTag("timeline_hotel_calendar_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hotel,
                    contentDescription = null,
                    tint = CatHotel,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (hotelCount > 0) "宿泊カレンダー($hotelCount)" else "宿泊カレンダー",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CatHotel
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAiItinerary)
                .testTag("timeline_ai_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "AI旅程提案",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenTimeZonePicker)
                .testTag("timeline_timezone_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (hasTimeDiff) {
                        "現地：$localCityShort (${TravelTimeZoneUtils.formatCompactOffsetFromJst(tripTzId, referenceDateIso)})"
                    } else {
                        "現地時間を設定（現在：日本時間）"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (hasTimeDiff) {
            TimelineClockView.entries.forEach { mode ->
                FilterChip(
                    selected = clockView == mode,
                    onClick = { onSelectClockView(mode) },
                    label = { Text(mode.labelJa) },
                    modifier = Modifier.testTag("clock_view_${mode.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun DateChipPill(
    dayTag: String,
    dateLabel: String,
    eventCount: Int,
    hasHotel: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (selected) 3.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = dayTag,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = OutfitDisplayFamily,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                    } else if (eventCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (eventCount > 0) "${eventCount}件" else "予定なし",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else if (eventCount > 0) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (hasHotel) {
                    Icon(
                        imageVector = Icons.Rounded.Hotel,
                        contentDescription = "宿泊ホテルあり",
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else CatHotel,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineEventRow(
    resolved: ResolvedScheduleTimes,
    hasTimeDiff: Boolean,
    localCityShort: String,
    clockView: TimelineClockView,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onOpenMap: () -> Unit,
    onDelete: () -> Unit
) {
    val event = resolved.event
    val category = event.resolvedCategory
    val durationLabel = remember(event.startTime, event.endTime) {
        TravelDateUtils.formatDurationJa(event.startTime, event.endTime)
    }

    val primaryIsJst = hasTimeDiff && clockView == TimelineClockView.JST
    val primaryStart = if (primaryIsJst) resolved.jstStartTime else resolved.localStartTime
    val primaryEnd = if (primaryIsJst) resolved.jstEndTime else resolved.localEndTime
    val primaryTag = if (!hasTimeDiff) "JST" else if (primaryIsJst) "日本" else "現地"

    val showSecondaryTime = hasTimeDiff && (clockView == TimelineClockView.DUAL)
    val secondaryStart = if (primaryIsJst) resolved.localStartTime else resolved.jstStartTime
    val secondaryDayDelta = if (primaryIsJst) -resolved.jstDayDeltaFromLocal else resolved.jstDayDeltaFromLocal
    val secondaryDayBadge = TravelTimeZoneUtils.formatDayDeltaBadge(secondaryDayDelta)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Left Time Column
        Column(
            modifier = Modifier
                .width(66.dp)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (hasTimeDiff) {
                Text(
                    text = primaryTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (primaryIsJst) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = primaryStart,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = OutfitDisplayFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!primaryEnd.isNullOrBlank()) {
                Text(
                    text = primaryEnd,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = OutfitDisplayFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showSecondaryTime) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "日本",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = secondaryStart,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = OutfitDisplayFamily,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (secondaryDayBadge.isNotEmpty()) {
                    Text(
                        text = "($secondaryDayBadge)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Center Timeline Rail & Category Node
        Column(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(14.dp)
                    .background(
                        if (isFirst) Color.Transparent
                        else MaterialTheme.colorScheme.outline
                    )
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(category.color),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon(),
                    contentDescription = category.labelJa,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(
                        if (isLast) Color.Transparent
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }

        // Right Schedule Event Card
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 14.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .testTag("timeline_event_card_${event.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = category.color.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = category.labelJa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = category.color,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (durationLabel != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = durationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (hasTimeDiff && event.resolvedTimeZoneMode == ScheduleTimeZoneMode.JST) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "日本時間入力",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("timeline_delete_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Counterpart timezone summary line when viewing single-zone (LOCAL or JST) abroad
                if (hasTimeDiff && clockView != TimelineClockView.DUAL) {
                    val altLabel = if (clockView == TimelineClockView.JST) {
                        val range = if (!resolved.localEndTime.isNullOrBlank()) {
                            "${resolved.localStartTime}〜${resolved.localEndTime}"
                        } else {
                            resolved.localStartTime
                        }
                        "現地（$localCityShort）：${TravelDateUtils.formatShortMonthDay(resolved.localDateIso)} $range"
                    } else {
                        val range = if (!resolved.jstEndTime.isNullOrBlank()) {
                            "${resolved.jstStartTime}〜${resolved.jstEndTime}"
                        } else {
                            resolved.jstStartTime
                        }
                        "日本時間：${TravelDateUtils.formatShortMonthDay(resolved.jstDateIso)} $range"
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = altLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (event.location.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = event.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onOpenMap,
                                modifier = Modifier.testTag("timeline_open_map_${event.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = stringResource(R.string.cd_open_maps),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (event.memo.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = event.memo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEventEditorSheet(
    trip: Trip,
    initialEvent: ScheduleEvent?,
    defaultDate: String,
    defaultTimeZoneMode: ScheduleTimeZoneMode,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        startTime: String,
        endTime: String?,
        timeZoneMode: ScheduleTimeZoneMode,
        title: String,
        location: String,
        category: ScheduleCategory,
        memo: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tripTzId = trip.resolvedTimeZoneId
    val hasTimeDiff = remember(tripTzId, trip.startDate) {
        TravelTimeZoneUtils.hasTimeDifferenceFromJst(tripTzId, trip.startDate)
    }
    val localCityShort = remember(tripTzId) {
        TravelTimeZoneUtils.shortCityLabel(tripTzId)
    }
    val tripDates = remember(trip.startDate, trip.endDate) {
        TravelDateUtils.generateDateRange(trip.startDate, trip.endDate)
    }

    var date by remember(initialEvent, defaultDate) {
        mutableStateOf(initialEvent?.date?.takeIf { it.isNotBlank() } ?: defaultDate)
    }
    var startTime by remember(initialEvent) {
        mutableStateOf(initialEvent?.startTime?.takeIf { it.isNotBlank() } ?: "09:00")
    }
    var endTime by remember(initialEvent) {
        mutableStateOf(initialEvent?.endTime ?: "")
    }
    var timeZoneMode by remember(initialEvent, defaultTimeZoneMode) {
        mutableStateOf(initialEvent?.resolvedTimeZoneMode ?: defaultTimeZoneMode)
    }
    var title by remember(initialEvent) { mutableStateOf(initialEvent?.title ?: "") }
    var location by remember(initialEvent) { mutableStateOf(initialEvent?.location ?: "") }
    var category by remember(initialEvent) {
        mutableStateOf(initialEvent?.resolvedCategory ?: ScheduleCategory.SIGHTSEEING)
    }
    var memo by remember(initialEvent) { mutableStateOf(initialEvent?.memo ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showCustomDatePicker by remember { mutableStateOf(false) }

    // Live conversion preview between Local and JST
    val previewConversion = remember(date, startTime, endTime, timeZoneMode, tripTzId, hasTimeDiff) {
        if (!hasTimeDiff || !TravelDateUtils.isValidDate(date) || !TravelDateUtils.isValidTime(startTime)) {
            null
        } else {
            val fromTz = if (timeZoneMode == ScheduleTimeZoneMode.JST) TravelTimeZoneUtils.JST_ID else tripTzId
            val toTz = if (timeZoneMode == ScheduleTimeZoneMode.JST) tripTzId else TravelTimeZoneUtils.JST_ID
            val convertedStart = TravelTimeZoneUtils.convertDateTime(date, startTime, fromTz, toTz)
            val convertedEnd = endTime.takeIf { it.isNotBlank() && TravelDateUtils.isValidTime(it) }
                ?.let { TravelTimeZoneUtils.convertDateTime(date, it, fromTz, toTz) }
            val targetLabel = if (timeZoneMode == ScheduleTimeZoneMode.JST) "現地（$localCityShort）" else "日本時間（JST）"
            val timeRange = if (convertedEnd != null) {
                "${convertedStart.timeHm} 〜 ${convertedEnd.timeHm}"
            } else {
                convertedStart.timeHm
            }
            val dayDeltaText = TravelTimeZoneUtils.formatDayDeltaBadge(convertedStart.dayDelta)
                .takeIf { it.isNotEmpty() }
                ?.let { "（$it）" } ?: ""
            "$targetLabel 換算：${TravelDateUtils.formatShortMonthDay(convertedStart.dateIso)} $timeRange$dayDeltaText"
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
            Text(
                text = if (initialEvent == null) "旅程に予定を追加" else "予定を編集",
                style = MaterialTheme.typography.titleLarge
            )

            // Timezone input basis toggle (Local vs JST)
            if (hasTimeDiff) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "入力する日時の基準",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = timeZoneMode == ScheduleTimeZoneMode.LOCAL,
                            onClick = { timeZoneMode = ScheduleTimeZoneMode.LOCAL },
                            leadingIcon = {
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("現地時間（$localCityShort）") },
                            modifier = Modifier.testTag("schedule_tz_local")
                        )
                        FilterChip(
                            selected = timeZoneMode == ScheduleTimeZoneMode.JST,
                            onClick = { timeZoneMode = ScheduleTimeZoneMode.JST },
                            leadingIcon = {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("日本時間（JST）") },
                            modifier = Modifier.testTag("schedule_tz_jst")
                        )
                    }
                }
            }

            // Date selector chips for trip days + custom date picker button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "日付：${TravelDateUtils.formatFullJapaneseDate(date)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { showCustomDatePicker = true }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("カレンダー")
                }
            }
            if (tripDates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tripDates.forEachIndexed { idx, d ->
                        FilterChip(
                            selected = date == d,
                            onClick = { date = d },
                            label = { Text("Day ${idx + 1} · ${TravelDateUtils.formatShortMonthDay(d)}") }
                        )
                    }
                }
            }

            // Start & End time selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeSelectCard(
                    label = "開始時刻 *",
                    timeValue = startTime,
                    onClick = { showStartTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_start_time_button")
                )
                Box(modifier = Modifier.weight(1f)) {
                    TimeSelectCard(
                        label = "終了時刻（任意）",
                        timeValue = endTime.ifBlank { "未設定" },
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_end_time_button")
                    )
                    if (endTime.isNotBlank()) {
                        IconButton(
                            onClick = { endTime = "" },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "終了時刻をクリア",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Live converted time preview banner
            if (previewConversion != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = previewConversion,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it; validationError = null },
                label = { Text("予定タイトル *") },
                placeholder = { Text("例：羽田空港 出発、清水寺 参拝、ホテルチェックイン") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_title_input")
            )

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 120) location = it },
                label = { Text("場所・スポット名（任意）") },
                placeholder = { Text("例：羽田空港 第3ターミナル / ワイキキビーチ") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_location_input")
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
                ScheduleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(cat.labelJa) },
                        modifier = Modifier.testTag("schedule_cat_${cat.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = memo,
                onValueChange = { if (it.length <= 300) memo = it },
                label = { Text("メモ・予約番号（任意）") },
                placeholder = { Text("例：便名・座席番号・予約確認コードなど") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_memo_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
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
                        val trimmedTitle = title.trim()
                        val cleanEnd = endTime.trim().takeIf { it.isNotEmpty() }
                        when {
                            trimmedTitle.isEmpty() -> validationError = "予定タイトルを入力してください"
                            !TravelDateUtils.isValidDate(date) -> validationError = "日付を選択してください"
                            !TravelDateUtils.isValidTime(startTime) -> validationError = "開始時刻を選択してください"
                            cleanEnd != null && cleanEnd < startTime ->
                                validationError = "終了時刻は開始時刻以降に設定してください"
                            else -> onSave(
                                date,
                                startTime,
                                cleanEnd,
                                if (hasTimeDiff) timeZoneMode else ScheduleTimeZoneMode.LOCAL,
                                trimmedTitle,
                                location.trim(),
                                category,
                                memo.trim()
                            )
                        }
                    },
                    modifier = Modifier.testTag("schedule_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showStartTimePicker) {
        val (h, m) = TravelDateUtils.parseHourMinute(startTime)
        val pickerState = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text("開始時刻を選択") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        startTime = TravelDateUtils.formatHourMinute(pickerState.hour, pickerState.minute)
                        if (endTime.isNotBlank() && endTime < startTime) {
                            endTime = ""
                        }
                        validationError = null
                        showStartTimePicker = false
                    }
                ) { Text("決定") }
            },
            dismissButton = {
                TextButton(onClick = { showStartTimePicker = false }) { Text("キャンセル") }
            }
        )
    }

    if (showEndTimePicker) {
        val seed = endTime.takeIf { it.isNotBlank() } ?: startTime
        val (h, m) = TravelDateUtils.parseHourMinute(seed)
        val defaultEndHour = if (endTime.isBlank()) (h + 1).coerceAtMost(23) else h
        val pickerState = rememberTimePickerState(initialHour = defaultEndHour, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text("終了時刻を選択") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = TravelDateUtils.formatHourMinute(pickerState.hour, pickerState.minute)
                        if (picked < startTime) {
                            validationError = "終了時刻は開始時刻（$startTime）以降にしてください"
                        } else {
                            endTime = picked
                            validationError = null
                        }
                        showEndTimePicker = false
                    }
                ) { Text("決定") }
            },
            dismissButton = {
                TextButton(onClick = { showEndTimePicker = false }) { Text("キャンセル") }
            }
        )
    }

    if (showCustomDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(date)
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            date = TravelDateUtils.millisToIsoUtc(millis)
                        }
                        showCustomDatePicker = false
                    }
                ) { Text("決定") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) { Text("キャンセル") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun TimeSelectCard(
    label: String,
    timeValue: String,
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeValue,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = OutfitDisplayFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun ScheduleCategory.icon(): ImageVector = when (this) {
    ScheduleCategory.TRANSPORT -> Icons.Rounded.DirectionsTransit
    ScheduleCategory.SIGHTSEEING -> Icons.Rounded.PhotoCamera
    ScheduleCategory.FOOD -> Icons.Rounded.Restaurant
    ScheduleCategory.HOTEL -> Icons.Rounded.Hotel
    ScheduleCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    ScheduleCategory.OTHER -> Icons.Rounded.EventNote
}

private fun openLocationInMaps(context: Context, location: String) {
    if (location.isBlank()) return
    val uri = Uri.parse("geo:0,0?q=${Uri.encode(location)}")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "地図アプリが見つかりませんでした", Toast.LENGTH_SHORT).show()
    }
}
