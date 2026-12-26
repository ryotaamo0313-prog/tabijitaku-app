package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalActivity
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Train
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BookingImageStore
import com.example.data.BookingItem
import com.example.data.BookingType
import com.example.data.TravelDateUtils
import com.example.data.Trip
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState
import java.io.File

@Composable
fun BookingsScreen(
    trip: Trip,
    bookingsState: UiState<List<BookingItem>>,
    onAddBooking: () -> Unit,
    onEditBooking: (BookingItem) -> Unit,
    onDeleteBooking: (BookingItem) -> Unit,
    onCopiedCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf<BookingType?>(null) }
    var previewImageFile by remember { mutableStateOf<File?>(null) }

    when (bookingsState) {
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
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = bookingsState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
        is UiState.Success -> {
            val allBookings = bookingsState.data
            val filtered = remember(allBookings, selectedFilter) {
                if (selectedFilter == null) allBookings else allBookings.filter { it.resolvedType == selectedFilter }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "booking_filter_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { selectedFilter = null },
                            label = { Text("すべて (${allBookings.size})") }
                        )
                        BookingType.entries.forEach { type ->
                            val cnt = allBookings.count { it.resolvedType == type }
                            FilterChip(
                                selected = selectedFilter == type,
                                onClick = { selectedFilter = if (selectedFilter == type) null else type },
                                label = { Text("${type.labelJa} ($cnt)") }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "bookings_empty") {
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
                                Icon(
                                    imageVector = Icons.Rounded.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("予約・チケット情報をひとまとめに", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "航空券の便名・予約番号、ホテル住所、QRコードのスクリーンショットを登録してすぐ開けます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = onAddBooking,
                                    modifier = Modifier.testTag("empty_add_booking_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("予約を追加")
                                }
                            }
                        }
                    }
                } else {
                    items(items = filtered, key = { it.id }) { booking ->
                        BookingVoucherCard(
                            booking = booking,
                            onClick = { onEditBooking(booking) },
                            onDelete = {
                                if (booking.localImagePath.isNotBlank()) {
                                    BookingImageStore.deleteFile(context, booking.localImagePath)
                                }
                                onDeleteBooking(booking)
                            },
                            onCopyCode = onCopiedCode,
                            onOpenImage = { file -> previewImageFile = file }
                        )
                    }
                }
            }
        }
    }

    previewImageFile?.let { file ->
        Dialog(
            onDismissRequest = { previewImageFile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewImageFile = null }
            ) {
                AsyncImage(
                    model = file,
                    contentDescription = "予約確認スクリーンショット",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { previewImageFile = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "閉じる",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun BookingVoucherCard(
    booking: BookingItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenImage: (File) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val type = booking.resolvedType
    val attachedFile = remember(booking.localImagePath) {
        BookingImageStore.resolveFile(context, booking.localImagePath)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("booking_card_${booking.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = type.color.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = type.icon(),
                            contentDescription = null,
                            tint = type.color,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = type.labelJa,
                            style = MaterialTheme.typography.labelSmall,
                            color = type.color,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = buildString {
                            append(TravelDateUtils.formatShortMonthDay(booking.date))
                            if (booking.time.isNotBlank()) append(" ${booking.time}")
                            if (booking.endDate.isNotBlank() && booking.endDate != booking.date) {
                                append(" 〜 ${TravelDateUtils.formatShortMonthDay(booking.endDate)}")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = OutfitDisplayFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = booking.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            val subInfo = listOfNotNull(
                booking.provider.takeIf { it.isNotBlank() },
                booking.seatOrRoom.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (subInfo.isNotBlank()) {
                Text(
                    text = subInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (booking.confirmationCode.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "予約番号・確認コード",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                            Text(
                                text = booking.confirmationCode,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = OutfitDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(booking.confirmationCode))
                                onCopyCode(booking.confirmationCode)
                            },
                            modifier = Modifier.testTag("booking_copy_code_${booking.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "予約番号をコピー",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (booking.location.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val uri = Uri.parse("geo:0,0?q=${Uri.encode(booking.location)}")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            runCatching { context.startActivity(intent) }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = stringResource(R.string.cd_open_maps),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = booking.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (booking.memo.isNotBlank()) {
                Text(
                    text = booking.memo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (attachedFile != null) {
                AsyncImage(
                    model = attachedFile,
                    contentDescription = "添付チケット画像",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenImage(attachedFile) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingEditorSheet(
    trip: Trip,
    initialBooking: BookingItem?,
    defaultType: BookingType = BookingType.FLIGHT,
    defaultDate: String? = null,
    defaultEndDate: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        type: BookingType,
        title: String,
        provider: String,
        confirmationCode: String,
        date: String,
        time: String,
        endDate: String,
        location: String,
        seatOrRoom: String,
        memo: String,
        localImagePath: String
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(initialBooking, defaultType) {
        mutableStateOf(initialBooking?.resolvedType ?: defaultType)
    }
    var title by remember(initialBooking) { mutableStateOf(initialBooking?.title ?: "") }
    var provider by remember(initialBooking) { mutableStateOf(initialBooking?.provider ?: "") }
    var confirmationCode by remember(initialBooking) { mutableStateOf(initialBooking?.confirmationCode ?: "") }
    var date by remember(initialBooking, defaultDate, trip.startDate) {
        mutableStateOf(
            initialBooking?.date?.takeIf { it.isNotBlank() }
                ?: defaultDate?.takeIf { it.isNotBlank() }
                ?: trip.startDate
        )
    }
    var time by remember(initialBooking) { mutableStateOf(initialBooking?.time ?: "") }
    var endDate by remember(initialBooking, defaultEndDate, defaultType) {
        mutableStateOf(
            initialBooking?.endDate
                ?: defaultEndDate
                ?: if (defaultType == BookingType.HOTEL) TravelDateUtils.addDays(defaultDate ?: trip.startDate, 1) else ""
        )
    }
    var location by remember(initialBooking) { mutableStateOf(initialBooking?.location ?: "") }
    var seatOrRoom by remember(initialBooking) { mutableStateOf(initialBooking?.seatOrRoom ?: "") }
    var memo by remember(initialBooking) { mutableStateOf(initialBooking?.memo ?: "") }
    var localImagePath by remember(initialBooking) { mutableStateOf(initialBooking?.localImagePath ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = BookingImageStore.copyFromPickerUri(context, uri)
            if (savedPath != null) {
                localImagePath = savedPath
            }
        }
    }

    val dateOptions = remember(trip.startDate, trip.endDate) {
        val base = TravelDateUtils.generateDateRange(trip.startDate, trip.endDate)
        if (base.isNotEmpty()) base + TravelDateUtils.addDays(base.last(), 1) else base
    }
    val isHotel = type == BookingType.HOTEL

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    initialBooking == null && isHotel -> "宿泊ホテルを登録"
                    initialBooking == null -> "予約・チケットを追加"
                    isHotel -> "宿泊ホテルを編集"
                    else -> "予約・チケットを編集"
                },
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BookingType.entries.forEach { bType ->
                    FilterChip(
                        selected = type == bType,
                        onClick = {
                            type = bType
                            if (bType == BookingType.HOTEL && (endDate.isBlank() || endDate <= date)) {
                                endDate = TravelDateUtils.addDays(date, 1)
                            }
                        },
                        label = { Text(bType.labelJa) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it; validationError = null },
                label = { Text(if (isHotel) "ホテル名 *" else "タイトル・便名・ホテル名 *") },
                placeholder = {
                    Text(
                        if (isHotel) "例：ディズニー・グランド・カリフォルニアン / アナハイム・マリオット"
                        else "例：JL045 羽田→LA / ホテル〇〇"
                    )
                },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = confirmationCode,
                    onValueChange = { if (it.length <= 60) confirmationCode = it },
                    label = { Text("予約番号・確認コード") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("booking_code_input")
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { if (it.length <= 5) time = it },
                    label = { Text(if (isHotel) "IN時刻" else "時刻 (HH:mm)") },
                    placeholder = { Text(if (isHotel) "15:00" else "10:30") },
                    singleLine = true,
                    modifier = Modifier.width(120.dp)
                )
            }

            // Start / Check-in Date selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${if (isHotel) "チェックイン日" else "日付"}：${TravelDateUtils.formatFullJapaneseDate(date)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { showStartDatePicker = true }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("カレンダー")
                }
            }
            if (dateOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dateOptions.forEach { d ->
                        FilterChip(
                            selected = date == d,
                            onClick = {
                                date = d
                                if (isHotel && (endDate.isBlank() || endDate <= d)) {
                                    endDate = TravelDateUtils.addDays(d, 1)
                                }
                            },
                            label = { Text(TravelDateUtils.formatShortMonthDay(d)) }
                        )
                    }
                }
            }

            // Check-out Date selector (always visible for Hotel bookings!)
            if (isHotel) {
                val effectiveOut = endDate.takeIf { it.isNotBlank() && it > date } ?: TravelDateUtils.addDays(date, 1)
                val nights = TravelDateUtils.daysBetween(date, effectiveOut).coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "チェックアウト日：${TravelDateUtils.formatShortMonthDay(effectiveOut)}（${nights}泊）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(
                        onClick = { showEndDatePicker = true },
                        modifier = Modifier.testTag("hotel_checkout_calendar_button")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("カレンダー")
                    }
                }
                val checkoutOptions = dateOptions.filter { it > date }
                if (checkoutOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        checkoutOptions.forEach { d ->
                            val n = TravelDateUtils.daysBetween(date, d)
                            FilterChip(
                                selected = effectiveOut == d,
                                onClick = { endDate = d },
                                label = { Text("${TravelDateUtils.formatShortMonthDay(d)} (${n}泊)") }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = provider,
                    onValueChange = { if (it.length <= 80) provider = it },
                    label = { Text(if (isHotel) "予約サイト・プラン" else "航空会社・予約サイト") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = seatOrRoom,
                    onValueChange = { if (it.length <= 60) seatOrRoom = it },
                    label = { Text(if (isHotel) "部屋タイプ・朝食" else "座席・部屋") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 120) location = it },
                label = { Text(if (isHotel) "ホテル住所・エリア" else "住所・ターミナル・集合場所") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = memo,
                onValueChange = { if (it.length <= 300) memo = it },
                label = { Text("メモ（任意）") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Zero-permission Android Photo Picker attachment
            val attachedFile = remember(localImagePath) {
                BookingImageStore.resolveFile(context, localImagePath)
            }
            if (attachedFile != null) {
                AsyncImage(
                    model = attachedFile,
                    contentDescription = "添付済みのチケット画像",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("booking_attach_image_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (attachedFile == null) "スクショ・QR画像を添付" else "画像を変更")
                }
                if (attachedFile != null) {
                    TextButton(onClick = { localImagePath = "" }) {
                        Text("画像を削除")
                    }
                }
            }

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
                            validationError = "タイトルを入力してください"
                        } else {
                            onSave(
                                type,
                                title.trim(),
                                provider.trim(),
                                confirmationCode.trim(),
                                date,
                                time.trim(),
                                endDate.trim(),
                                location.trim(),
                                seatOrRoom.trim(),
                                memo.trim(),
                                localImagePath
                            )
                        }
                    },
                    modifier = Modifier.testTag("booking_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(date)
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = TravelDateUtils.millisToIsoUtc(millis)
                            date = picked
                            if (isHotel && (endDate.isBlank() || endDate <= picked)) {
                                endDate = TravelDateUtils.addDays(picked, 1)
                            }
                        }
                        showStartDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showEndDatePicker) {
        val initialOut = endDate.takeIf { it.isNotBlank() && it > date } ?: TravelDateUtils.addDays(date, 1)
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(initialOut)
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = TravelDateUtils.millisToIsoUtc(millis)
                            endDate = if (picked > date) picked else TravelDateUtils.addDays(date, 1)
                        }
                        showEndDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun BookingType.icon(): ImageVector = when (this) {
    BookingType.FLIGHT -> Icons.Rounded.Flight
    BookingType.HOTEL -> Icons.Rounded.Hotel
    BookingType.TRAIN -> Icons.Rounded.Train
    BookingType.ACTIVITY -> Icons.Rounded.LocalActivity
    BookingType.RENTAL_CAR -> Icons.Rounded.DirectionsCar
    BookingType.OTHER -> Icons.Rounded.ConfirmationNumber
}
