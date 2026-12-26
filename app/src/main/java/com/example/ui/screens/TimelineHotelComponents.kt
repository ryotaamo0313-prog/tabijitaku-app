package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookingItem
import com.example.data.BookingType
import com.example.data.TravelDateUtils
import com.example.ui.theme.CatHotel
import com.example.ui.theme.OutfitDisplayFamily

/**
 * Hotel stay matching helpers for Calendar / Timeline integration.
 * A hotel stay covers night [date] when:
 * - checkIn == date (single night or check-in night), OR
 * - checkIn <= date && date < checkOut (multi-night stay).
 */
object HotelCalendarUtils {
    fun hotelBookingsFrom(allBookings: List<BookingItem>): List<BookingItem> =
        allBookings.filter { it.resolvedType == BookingType.HOTEL }

    fun hotelsStayingOn(hotels: List<BookingItem>, isoDate: String): List<BookingItem> =
        hotels.filter { hotel ->
            if (!TravelDateUtils.isValidDate(hotel.date)) return@filter false
            if (hotel.endDate.isBlank() || hotel.endDate <= hotel.date) {
                hotel.date == isoDate
            } else {
                isoDate >= hotel.date && isoDate < hotel.endDate
            }
        }

    fun hotelsCheckingOutOn(hotels: List<BookingItem>, isoDate: String): List<BookingItem> =
        hotels.filter { hotel ->
            hotel.endDate.isNotBlank() && hotel.endDate > hotel.date && hotel.endDate == isoDate
        }

    fun stayProgressBadge(hotel: BookingItem, isoDate: String): String {
        val totalNights = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
            TravelDateUtils.daysBetween(hotel.date, hotel.endDate).coerceAtLeast(1)
        } else {
            1
        }
        val nightIndex = (TravelDateUtils.daysBetween(hotel.date, isoDate) + 1).coerceIn(1, totalNights)
        return when {
            totalNights == 1 -> "1泊"
            nightIndex == 1 -> "チェックイン（1/${totalNights}泊目）"
            else -> "${nightIndex}/${totalNights}泊目"
        }
    }

    fun allCoveredDates(hotels: List<BookingItem>): List<String> =
        hotels.flatMap { hotel ->
            if (!TravelDateUtils.isValidDate(hotel.date)) {
                emptyList()
            } else if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                TravelDateUtils.generateDateRange(hotel.date, hotel.endDate)
            } else {
                listOf(hotel.date)
            }
        }
}

@Composable
fun DailyStayHotelSection(
    dateIso: String,
    stayingHotels: List<BookingItem>,
    checkingOutHotels: List<BookingItem>,
    onAddHotel: () -> Unit,
    onEditHotel: (BookingItem) -> Unit,
    onDeleteHotel: (BookingItem) -> Unit,
    onOpenMap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Check-out morning indicator
        checkingOutHotels.forEach { checkoutHotel ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CatHotel.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, CatHotel.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onEditHotel(checkoutHotel) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Logout,
                        contentDescription = null,
                        tint = CatHotel,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "チェックアウト：${checkoutHotel.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CatHotel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (stayingHotels.isEmpty()) {
            // Compact prompt card to register hotel for this night
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = CatHotel.copy(alpha = 0.07f),
                border = BorderStroke(1.dp, CatHotel.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CatHotel.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hotel,
                                contentDescription = null,
                                tint = CatHotel,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "この日の宿泊ホテル",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "チェックイン〜アウト日でカレンダーに反映",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onAddHotel,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("timeline_add_hotel_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ホテル登録", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else {
            stayingHotels.forEach { hotel ->
                val progressBadge = HotelCalendarUtils.stayProgressBadge(hotel, dateIso)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = CatHotel.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, CatHotel.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onEditHotel(hotel) }
                        .testTag("timeline_hotel_card_${hotel.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CatHotel),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hotel,
                                    contentDescription = "宿泊ホテル",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CatHotel
                                    ) {
                                        Text(
                                            text = "宿泊ホテル",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = progressBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CatHotel,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = hotel.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hotel.location.isNotBlank()) {
                                IconButton(onClick = { onOpenMap(hotel.location) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = stringResource(R.string.cd_open_maps),
                                        tint = CatHotel,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteHotel(hotel) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        val detailParts = buildList {
                            val span = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                                "${TravelDateUtils.formatShortMonthDay(hotel.date)} 〜 ${TravelDateUtils.formatShortMonthDay(hotel.endDate)}"
                            } else {
                                TravelDateUtils.formatShortMonthDay(hotel.date)
                            }
                            add(span)
                            if (hotel.time.isNotBlank()) add("IN ${hotel.time}")
                            if (hotel.seatOrRoom.isNotBlank()) add(hotel.seatOrRoom)
                            if (hotel.confirmationCode.isNotBlank()) add("予約番号: ${hotel.confirmationCode}")
                        }
                        Text(
                            text = detailParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 42.dp, end = 8.dp)
                        )
                        if (hotel.location.isNotBlank()) {
                            Row(
                                modifier = Modifier.padding(start = 42.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = CatHotel,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = hotel.location,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripHotelCalendarSheet(
    tripStartDate: String,
    tripDates: List<String>,
    selectedDate: String,
    eventCountByDate: Map<String, Int>,
    hotelBookings: List<BookingItem>,
    onSelectDate: (String) -> Unit,
    onAddHotelForDate: (String) -> Unit,
    onEditHotel: (BookingItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "日程・宿泊ホテルカレンダー",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
            Text(
                text = "日ごとの予定数と宿泊ホテルを一覧で確認・登録できます。タップでその日のタイムラインへ移動します。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items = tripDates, key = { _, d -> d }) { idx, date ->
                    val staying = HotelCalendarUtils.hotelsStayingOn(hotelBookings, date)
                    val checkOut = HotelCalendarUtils.hotelsCheckingOutOn(hotelBookings, date)
                    val evCount = eventCountByDate[date] ?: 0
                    val isSelected = date == selectedDate
                    val dayNum = TravelDateUtils.daysBetween(tripStartDate, date) + 1

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                onSelectDate(date)
                                onDismiss()
                            }
                            .testTag("calendar_overview_day_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.width(74.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = if (dayNum >= 1) "DAY $dayNum" else "予定日",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = OutfitDisplayFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = TravelDateUtils.formatShortMonthDay(date),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "予定 ${evCount}件",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (checkOut.isNotEmpty()) {
                                    Text(
                                        text = "OUT: ${checkOut.joinToString(", ") { it.title }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (staying.isNotEmpty()) {
                                    staying.forEach { hotel ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = CatHotel.copy(alpha = 0.14f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    onDismiss()
                                                    onEditHotel(hotel)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Hotel,
                                                    contentDescription = null,
                                                    tint = CatHotel,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = hotel.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CatHotel,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onAddHotelForDate(date)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("この日の宿泊ホテルを登録", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
