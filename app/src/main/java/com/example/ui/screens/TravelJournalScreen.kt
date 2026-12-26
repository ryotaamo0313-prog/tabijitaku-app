package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BookingImageStore
import com.example.data.JournalEntry
import com.example.data.JournalMood
import com.example.data.TravelDateUtils
import com.example.data.Trip
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState
import java.io.File
import java.util.Locale

@Composable
fun TravelJournalScreen(
    trip: Trip,
    journalState: UiState<List<JournalEntry>>,
    onAddEntry: () -> Unit,
    onEditEntry: (JournalEntry) -> Unit,
    onDeleteEntry: (JournalEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedDateFilter by remember { mutableStateOf<String?>(null) }
    var previewImageFile by remember { mutableStateOf<File?>(null) }

    when (journalState) {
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
                        text = journalState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
        is UiState.Success -> {
            val allEntries = journalState.data
            val filtered = remember(allEntries, selectedDateFilter) {
                if (selectedDateFilter == null) allEntries
                else allEntries.filter { it.date == selectedDateFilter }
            }
            val datesWithEntries = remember(allEntries) {
                allEntries.map { it.date }.distinct().sortedDescending()
            }
            val photoCount = remember(allEntries) {
                allEntries.count { it.localImagePath.isNotBlank() }
            }
            val avgRating = remember(allEntries) {
                if (allEntries.isEmpty()) 0.0 else allEntries.map { it.ratingInt }.average()
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Strip
                item(key = "journal_summary_header") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            JournalStatMetric(value = "${allEntries.size}", label = "思い出")
                            JournalStatMetric(value = "${photoCount}", label = "写真付き")
                            JournalStatMetric(
                                value = if (allEntries.isEmpty()) "—" else "★${"%.1f".format(Locale.US, avgRating)}",
                                label = "平均評価"
                            )
                        }
                    }
                }

                // Date Filter Strip
                if (datesWithEntries.isNotEmpty()) {
                    item(key = "journal_date_filter") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedDateFilter == null,
                                onClick = { selectedDateFilter = null },
                                label = { Text("すべて (${allEntries.size})") }
                            )
                            datesWithEntries.forEach { date ->
                                val cnt = allEntries.count { it.date == date }
                                FilterChip(
                                    selected = selectedDateFilter == date,
                                    onClick = { selectedDateFilter = if (selectedDateFilter == date) null else date },
                                    label = { Text("${TravelDateUtils.formatShortMonthDay(date)} ($cnt)") }
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "journal_empty") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "旅の思い出・写真メモを残そう",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "楽しかったアトラクションや美味しかったグルメ、ホテルの感想を写真や星評価と一緒に記録できます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = onAddEntry,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("journal_empty_add_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("最初の思い出を記録")
                                }
                            }
                        }
                    }
                } else {
                    items(items = filtered, key = { it.id }) { entry ->
                        JournalEntryCard(
                            entry = entry,
                            onClick = { onEditEntry(entry) },
                            onOpenPhoto = { file -> previewImageFile = file },
                            onDelete = {
                                if (entry.localImagePath.isNotBlank()) {
                                    BookingImageStore.deleteFile(context, entry.localImagePath)
                                }
                                onDeleteEntry(entry)
                            }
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
                    contentDescription = "思い出の写真",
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
                    Icon(Icons.Rounded.Close, contentDescription = "閉じる", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun JournalStatMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = OutfitDisplayFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun JournalEntryCard(
    entry: JournalEntry,
    onClick: () -> Unit,
    onOpenPhoto: (File) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val mood = entry.resolvedMood
    val photoFile = remember(entry.localImagePath) {
        BookingImageStore.resolveFile(context, entry.localImagePath)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("journal_card_${entry.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clickable { onOpenPhoto(photoFile) }
                )
            }

            Column(
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = TravelDateUtils.formatShortMonthDay(entry.date),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = OutfitDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = mood.badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = mood.labelJa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = mood.badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (entry.authorName.isNotBlank()) {
                            Text(
                                text = "by ${entry.authorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("journal_delete_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Star Rating Row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (star in 1..5) {
                        Icon(
                            imageVector = if (star <= entry.ratingInt) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (star <= entry.ratingInt) AccentAmber else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 10.dp)
                )

                if (entry.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = entry.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (entry.content.isNotBlank()) {
                    Text(
                        text = entry.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.padding(end = 10.dp, top = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEntryEditorSheet(
    trip: Trip,
    initialEntry: JournalEntry?,
    defaultAuthorName: String,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        title: String,
        location: String,
        rating: Int,
        mood: JournalMood,
        content: String,
        localImagePath: String,
        authorName: String
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tripDates = remember(trip.startDate, trip.endDate) {
        TravelDateUtils.generateDateRange(trip.startDate, trip.endDate)
    }

    var date by remember(initialEntry, trip.startDate) {
        mutableStateOf(initialEntry?.date?.takeIf { it.isNotBlank() } ?: trip.startDate)
    }
    var title by remember(initialEntry) { mutableStateOf(initialEntry?.title ?: "") }
    var location by remember(initialEntry) { mutableStateOf(initialEntry?.location ?: "") }
    var rating by remember(initialEntry) { mutableIntStateOf(initialEntry?.ratingInt ?: 5) }
    var mood by remember(initialEntry) { mutableStateOf(initialEntry?.resolvedMood ?: JournalMood.AMAZING) }
    var content by remember(initialEntry) { mutableStateOf(initialEntry?.content ?: "") }
    var localImagePath by remember(initialEntry) { mutableStateOf(initialEntry?.localImagePath ?: "") }
    var authorName by remember(initialEntry, defaultAuthorName) {
        mutableStateOf(initialEntry?.authorName?.takeIf { it.isNotBlank() } ?: defaultAuthorName)
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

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
                text = if (initialEntry == null) "旅の思い出を記録" else "旅ログを編集",
                style = MaterialTheme.typography.titleLarge
            )

            // Date selector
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
                TextButton(onClick = { showDatePicker = true }) {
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
                            label = { Text("Day${idx + 1} ${TravelDateUtils.formatShortMonthDay(d)}") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it; validationError = null },
                label = { Text("ハイライト・タイトル *") },
                placeholder = { Text("例：ライズ・オブ・ザ・レジスタンスが最高だった！") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_title_input")
            )

            // Location + quick California spot suggestions
            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 120) location = it },
                label = { Text("場所・パーク・お店（任意）") },
                placeholder = { Text("例：ディズニーランド / ユニバーサル・スタジオ") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_location_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ディズニーランド", "DCA", "ユニバーサル", "ダウンタウン・ディズニー", "ホテル").forEach { spot ->
                    FilterChip(
                        selected = location == spot,
                        onClick = { location = spot },
                        label = { Text(spot) }
                    )
                }
            }

            // Star Rating Selector (48dp IconButtons)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("おすすめ度・満足度", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (star in 1..5) {
                        IconButton(
                            onClick = { rating = star },
                            modifier = Modifier.testTag("journal_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "星$star",
                                tint = if (star <= rating) AccentAmber else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Mood chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("気分タグ", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JournalMood.entries.forEach { m ->
                        FilterChip(
                            selected = mood == m,
                            onClick = { mood = m },
                            label = { Text(m.labelJa) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { if (it.length <= 600) content = it },
                label = { Text("感想・メモ") },
                placeholder = { Text("待ち時間や食べたもの、また来たいポイントなどを自由に記録") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_content_input")
            )

            // Photo Picker Preview
            val attachedFile = remember(localImagePath) {
                BookingImageStore.resolveFile(context, localImagePath)
            }
            if (attachedFile != null) {
                AsyncImage(
                    model = attachedFile,
                    contentDescription = "選択した思い出写真",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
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
                    modifier = Modifier.testTag("journal_pick_photo_button")
                ) {
                    Icon(
                        imageVector = if (attachedFile == null) Icons.Rounded.AddPhotoAlternate else Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (attachedFile == null) "写真を追加" else "写真を変更")
                }
                if (attachedFile != null) {
                    TextButton(onClick = { localImagePath = "" }) {
                        Text("写真を外す")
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
                                date,
                                title.trim(),
                                location.trim(),
                                rating,
                                mood,
                                content.trim(),
                                localImagePath,
                                authorName.trim()
                            )
                        }
                    },
                    modifier = Modifier.testTag("journal_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = TravelDateUtils.isoToUtcMillis(date)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            date = TravelDateUtils.millisToIsoUtc(it)
                        }
                        showDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
