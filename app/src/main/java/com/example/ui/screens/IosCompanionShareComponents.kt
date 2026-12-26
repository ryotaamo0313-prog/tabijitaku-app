package com.example.ui.screens

import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BookingType
import com.example.data.IcsExportScope
import com.example.data.IosCalendarAndTextExporter
import com.example.data.IosFileShareHelper
import com.example.data.IosHtmlShioriGenerator
import com.example.data.IosPdfShioriGenerator
import com.example.data.ParkPlanStatus
import com.example.data.ShioriFormat
import com.example.data.TextShareSection
import com.example.data.TravelDateUtils
import com.example.data.TripExportSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PendingSaveKind {
    PDF_SHIORI,
    HTML_SHIORI,
    ICS_CALENDAR
}

@Composable
fun IosCompanionShareContent(
    snapshot: TripExportSnapshot,
    isOwner: Boolean,
    onGenerateInviteCode: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(ShioriFormat.PDF) }
    var selectedIcsScope by remember { mutableStateOf(IcsExportScope.ALL) }
    var selectedTextSection by remember { mutableStateOf(TextShareSection.ALL) }
    var isExporting by remember { mutableStateOf(false) }
    var previewHtml by remember { mutableStateOf<String?>(null) }
    var pendingSaveKind by remember { mutableStateOf<PendingSaveKind?>(null) }

    val trip = snapshot.trip
    val hotelCount = remember(snapshot.bookings) {
        snapshot.bookings.count { it.resolvedType == BookingType.HOTEL }
    }
    val activeParkCount = remember(snapshot.parkPlans) {
        snapshot.parkPlans.count { it.resolvedStatus != ParkPlanStatus.NONE }
    }
    val (icsEventsCount, icsHotelsCount) = remember(snapshot, selectedIcsScope) {
        IosCalendarAndTextExporter.countItemsForScope(snapshot, selectedIcsScope)
    }
    val icsTotalCount = icsEventsCount + icsHotelsCount

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val kind = pendingSaveKind
        pendingSaveKind = null
        if (uri == null || kind != PendingSaveKind.PDF_SHIORI) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                runCatching { IosPdfShioriGenerator.generatePdfBytes(snapshot) }
                    .fold(
                        onSuccess = { bytes -> IosFileShareHelper.writeBytesToUri(context, uri, bytes) },
                        onFailure = { err -> Result.failure(err) }
                    )
            }
            isExporting = false
            result.onSuccess {
                onFeedback("PDFしおりを端末に保存しました（LINEの「＋ → ファイル」からも送れます）")
            }.onFailure { err ->
                onFeedback(err.message ?: "PDFの保存に失敗しました")
            }
        }
    }

    val saveHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val kind = pendingSaveKind
        pendingSaveKind = null
        if (uri == null || kind != PendingSaveKind.HTML_SHIORI) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                runCatching { IosHtmlShioriGenerator.generateHtmlBytes(snapshot) }
                    .fold(
                        onSuccess = { bytes -> IosFileShareHelper.writeBytesToUri(context, uri, bytes) },
                        onFailure = { err -> Result.failure(err) }
                    )
            }
            isExporting = false
            result.onSuccess {
                onFeedback("HTMLしおりを端末に保存しました（LINEの「＋ → ファイル」からも送れます）")
            }.onFailure { err ->
                onFeedback(err.message ?: "HTMLの保存に失敗しました")
            }
        }
    }

    val saveIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        val kind = pendingSaveKind
        pendingSaveKind = null
        if (uri == null || kind != PendingSaveKind.ICS_CALENDAR) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                val ics = IosCalendarAndTextExporter.generateIcs(snapshot, selectedIcsScope)
                if (ics.totalCount == 0) {
                    Result.failure(IllegalStateException("書き出せる予定や宿泊ホテルがありません"))
                } else {
                    IosFileShareHelper.writeBytesToUri(
                        context = context,
                        destinationUri = uri,
                        bytes = ics.icsContent.toByteArray(Charsets.UTF_8)
                    )
                }
            }
            isExporting = false
            result.onSuccess {
                onFeedback("カレンダー（.ics）を端末に保存しました")
            }.onFailure { err ->
                onFeedback(err.message ?: "カレンダーの保存に失敗しました")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Intro guidance banner
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneIphone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "iPhone・LINE 共有＆リアルタイム同期",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Web版を公開するとiPhoneとリアルタイム共同編集できます。公開前やオフライン閲覧にはPDF・HTMLしおりやカレンダー(.ics)もすぐ使えます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // 1. Web App (PWA) Real-time Sync Card (with live reachability test & publish guide)
        WebRealtimeSyncCard(
            trip = trip,
            isOwner = isOwner,
            onGenerateInviteCode = onGenerateInviteCode,
            onFeedback = onFeedback
        )

        // 2. Shiori File Export Card (PDF & Zero-JS HTML)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "② しおりファイルを送る（PDF / HTML）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (selectedFormat == ShioriFormat.PDF) {
                                "PDFはLINEトーク内でそのまま綺麗に全ページ閲覧・拡大できます"
                            } else {
                                "HTMLはJS不要・UTF-8 BOM付きでiPhoneでも文字化けせず全項目表示されます"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShioriFormat.entries.forEach { format ->
                        FilterChip(
                            selected = selectedFormat == format,
                            onClick = { selectedFormat = format },
                            label = { Text(format.labelJa) },
                            modifier = Modifier.testTag("shiori_format_${format.name.lowercase()}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append("収録内容：予定 ${snapshot.scheduleEvents.size}件・宿泊 ${hotelCount}件・持ち物 ${snapshot.packingItems.size}件・準備 ${snapshot.prepTasks.size}件")
                            if (activeParkCount > 0) append("・3パーク ${activeParkCount}件")
                            if (snapshot.journalEntries.isNotEmpty()) append("・旅ログ ${snapshot.journalEntries.size}件")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            scope.launch {
                                isExporting = true
                                val format = selectedFormat
                                val fileName = IosFileShareHelper.buildSafeExportFileName(
                                    prefix = "tabijitaku_shiori",
                                    startDate = trip.startDate,
                                    extension = format.extension
                                )
                                val bytesResult = withContext(Dispatchers.IO) {
                                    runCatching {
                                        when (format) {
                                            ShioriFormat.PDF -> IosPdfShioriGenerator.generatePdfBytes(snapshot)
                                            ShioriFormat.HTML -> IosHtmlShioriGenerator.generateHtmlBytes(snapshot)
                                        }
                                    }
                                }
                                isExporting = false
                                bytesResult.onSuccess { bytes ->
                                    IosFileShareHelper.shareExportBytes(
                                        context = context,
                                        fileName = fileName,
                                        mimeType = format.shareMimeType,
                                        bytes = bytes,
                                        chooserTitle = "${format.shortLabelJa}しおりをLINE等で送信"
                                    ).onSuccess {
                                        onFeedback("${format.shortLabelJa}しおりの共有画面を開きました")
                                    }.onFailure { err ->
                                        onFeedback(err.message ?: "しおりの共有に失敗しました")
                                    }
                                }.onFailure { err ->
                                    onFeedback(err.message ?: "しおりの作成に失敗しました")
                                }
                            }
                        },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_shiori_file_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("LINE等で送る")
                    }

                    OutlinedButton(
                        onClick = {
                            if (isExporting) return@OutlinedButton
                            val format = selectedFormat
                            val fileName = IosFileShareHelper.buildSafeExportFileName(
                                prefix = "tabijitaku_shiori",
                                startDate = trip.startDate,
                                extension = format.extension
                            )
                            when (format) {
                                ShioriFormat.PDF -> {
                                    pendingSaveKind = PendingSaveKind.PDF_SHIORI
                                    savePdfLauncher.launch(fileName)
                                }
                                ShioriFormat.HTML -> {
                                    pendingSaveKind = PendingSaveKind.HTML_SHIORI
                                    saveHtmlLauncher.launch(fileName)
                                }
                            }
                        },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_shiori_file_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("端末に保存")
                    }
                }

                if (selectedFormat == ShioriFormat.HTML) {
                    OutlinedButton(
                        onClick = {
                            previewHtml = IosHtmlShioriGenerator.generateHtml(snapshot)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_html_shiori_button")
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("HTMLしおりを事前プレビュー（JS無効で確認）")
                    }
                }

                Text(
                    text = "※ 機種によりLINE共有先に出ない場合は「端末に保存」後、LINEトークの「＋ → ファイル」から添付できます。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. iPhone Standard Calendar (.ics) Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "③ iPhone標準カレンダー(.ics)を送る",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "LINEやメールで送ってiPhoneで開くと、旅程と連泊ホテルを一括登録できます",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IcsExportScope.entries.forEach { icsScope ->
                        FilterChip(
                            selected = selectedIcsScope == icsScope,
                            onClick = { selectedIcsScope = icsScope },
                            label = { Text(icsScope.labelJa) },
                            modifier = Modifier.testTag("ics_scope_${icsScope.name.lowercase()}")
                        )
                    }
                }

                val scopeDaySuffix = if (selectedIcsScope == IcsExportScope.SELECTED_DAY) {
                    val d = snapshot.selectedDate ?: trip.startDate
                    "（${TravelDateUtils.formatShortMonthDay(d)}）"
                } else ""
                Text(
                    text = if (icsTotalCount > 0) {
                        "書き出し対象$scopeDaySuffix：予定 ${icsEventsCount}件・宿泊ホテル ${icsHotelsCount}件"
                    } else {
                        "この条件に該当する予定・宿泊ホテルがまだ登録されていません"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (icsTotalCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val result = IosCalendarAndTextExporter.generateIcs(snapshot, selectedIcsScope)
                            if (result.totalCount == 0) {
                                onFeedback("書き出せる予定や宿泊ホテルがありません")
                                return@OutlinedButton
                            }
                            val fileName = IosFileShareHelper.buildSafeExportFileName(
                                prefix = "tabijitaku_calendar",
                                startDate = trip.startDate,
                                extension = "ics"
                            )
                            IosFileShareHelper.shareExportTextAsFile(
                                context = context,
                                fileName = fileName,
                                mimeType = "application/octet-stream",
                                content = result.icsContent,
                                chooserTitle = "iPhoneカレンダー(.ics)を送信"
                            ).onSuccess {
                                onFeedback("カレンダーファイル（${result.totalCount}件）の共有画面を開きました")
                            }.onFailure { err ->
                                onFeedback(err.message ?: "カレンダー出力に失敗しました")
                            }
                        },
                        enabled = icsTotalCount > 0 && !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_ios_ics_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LINE等で送る")
                    }

                    OutlinedButton(
                        onClick = {
                            val fileName = IosFileShareHelper.buildSafeExportFileName(
                                prefix = "tabijitaku_calendar",
                                startDate = trip.startDate,
                                extension = "ics"
                            )
                            pendingSaveKind = PendingSaveKind.ICS_CALENDAR
                            saveIcsLauncher.launch(fileName)
                        },
                        enabled = icsTotalCount > 0 && !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_ios_ics_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("端末に保存")
                    }
                }
            }
        }

        // 3. LINE / Message Text Summary Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "④ LINE・メッセージ用にテキスト共有",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextShareSection.entries.forEach { sec ->
                        FilterChip(
                            selected = selectedTextSection == sec,
                            onClick = { selectedTextSection = sec },
                            label = { Text(sec.labelJa) },
                            modifier = Modifier.testTag("text_section_${sec.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val text = IosCalendarAndTextExporter.generateLineText(snapshot, selectedTextSection)
                            clipboard.setText(AnnotatedString(text))
                            onFeedback("「${selectedTextSection.labelJa}」のテキストをコピーしました")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_line_text_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("コピー")
                    }
                    Button(
                        onClick = {
                            val text = IosCalendarAndTextExporter.generateLineText(snapshot, selectedTextSection)
                            IosFileShareHelper.sharePlainText(
                                context = context,
                                chooserTitle = "旅行プランをテキスト共有",
                                subject = "${trip.title}（${selectedTextSection.labelJa}）",
                                body = text
                            ).onFailure { err ->
                                onFeedback(err.message ?: "テキスト共有に失敗しました")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_line_text_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LINE等で送る")
                    }
                }
            }
        }
    }

    val htmlToPreview = previewHtml
    if (htmlToPreview != null) {
        HtmlShioriPreviewDialog(
            title = "${trip.title.ifBlank { "しおり" }} プレビュー",
            htmlContent = htmlToPreview,
            onDismiss = { previewHtml = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HtmlShioriPreviewDialog(
    title: String,
    htmlContent: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, maxLines = 1) },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_html_preview_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "プレビューを閉じる")
                        }
                    }
                )
            }
        ) { innerPadding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // Intentionally disable JavaScript to verify exact rendering parity
                        // with iPhone LINE in-app viewer and iOS Quick Look.
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.defaultTextEncodingName = "UTF-8"
                        loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                    }
                },
                update = { webView ->
                    webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                }
            )
        }
    }
}
