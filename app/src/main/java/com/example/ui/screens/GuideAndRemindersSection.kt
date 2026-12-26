package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.GuideItem
import com.example.data.GuideItemKind
import com.example.data.Trip
import com.example.notifications.TravelReminderManager
import com.example.notifications.TripReminderPrefs

@Composable
fun DepartureRemindersCard(
    trip: Trip,
    unpackedCount: Int,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var prefs by remember(trip.id) { mutableStateOf(TravelReminderManager.loadPrefs(context, trip.id)) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAction?.invoke()
            pendingAction = null
        } else {
            pendingAction = null
            onFeedback("通知の許可が必要です。端末の設定から通知をオンにできます。")
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    fun applyPrefs(next: TripReminderPrefs) {
        val enabling = (next.threeDaysBefore && !prefs.threeDaysBefore) ||
            (next.oneDayBefore && !prefs.oneDayBefore) ||
            (next.departureMorning && !prefs.departureMorning)
        if (enabling) {
            runWithNotificationPermission {
                prefs = next
                TravelReminderManager.updatePrefsAndSchedule(context, trip, next, unpackedCount)
                onFeedback("出発前リマインダーを設定しました")
            }
        } else {
            prefs = next
            TravelReminderManager.updatePrefsAndSchedule(context, trip, next, unpackedCount)
            onFeedback("リマインダーを更新しました")
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("出発前リマインダー通知", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(
                    onClick = {
                        runWithNotificationPermission {
                            TravelReminderManager.sendTestNotification(context, trip, unpackedCount)
                            onFeedback("テスト通知を送信しました")
                        }
                    },
                    modifier = Modifier.testTag("reminder_test_button")
                ) {
                    Text("テスト通知")
                }
            }

            ReminderSwitchRow(
                label = "出発3日前（20:00）",
                subtitle = "荷造りスタートのお知らせ",
                checked = prefs.threeDaysBefore,
                onCheckedChange = { applyPrefs(prefs.copy(threeDaysBefore = it)) }
            )
            ReminderSwitchRow(
                label = "出発前日（20:00）",
                subtitle = "忘れ物・充電の最終チェック",
                checked = prefs.oneDayBefore,
                onCheckedChange = { applyPrefs(prefs.copy(oneDayBefore = it)) }
            )
            ReminderSwitchRow(
                label = "出発当日の朝（07:30）",
                subtitle = "出発日の持ち物＆旅程リマインド",
                checked = prefs.departureMorning,
                onCheckedChange = { applyPrefs(prefs.copy(departureMorning = it)) }
            )
        }
    }
}

@Composable
private fun ReminderSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun LocalGuideHeaderCard(
    destination: String,
    itemCount: Int,
    onOpenAiGuide: () -> Unit,
    onAddStarterRules: () -> Unit,
    onAddCustomGuide: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "${destination}の現地ガイド（${itemCount}件）",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "緊急連絡先・現地フレーズ・機内持ち込みルールやマナーをまとめておくと現地で安心です。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenAiGuide,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("guide_ai_generate_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AIで自動作成", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onAddStarterRules,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("guide_starter_rules_button")
                ) {
                    Text("定番持ち込みルール", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onAddCustomGuide,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("guide_add_custom_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("追加", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun GuideItemCard(
    item: GuideItem,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val kind = item.resolvedKind
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = kind.icon(),
                    contentDescription = null,
                    tint = if (kind == GuideItemKind.EMERGENCY) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (item.phoneNumber.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${item.phoneNumber}"))
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "電話アプリで開く",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 8.dp)
            )
            if (item.pronunciation.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "読み：${item.pronunciation}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (item.phoneNumber.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "TEL：${item.phoneNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideItemEditorSheet(
    onDismiss: () -> Unit,
    onSave: (kind: GuideItemKind, title: String, content: String, pronunciation: String, phoneNumber: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var kind by remember { mutableStateOf(GuideItemKind.PHRASE) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var pronunciation by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("現地ガイドメモを追加", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideItemKind.entries.forEach { k ->
                    FilterChip(
                        selected = kind == k,
                        onClick = { kind = k },
                        label = { Text(k.labelJa) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it; validationError = null },
                label = { Text(if (kind == GuideItemKind.PHRASE) "日本語の意味 *" else "見出し *") },
                placeholder = {
                    Text(
                        when (kind) {
                            GuideItemKind.EMERGENCY -> "例：警察・救急、日本国大使館"
                            GuideItemKind.PHRASE -> "例：お会計をお願いします"
                            GuideItemKind.RULE -> "例：機内持ち込み液体ルール"
                            GuideItemKind.TIP -> "例：チップの目安、コンセント形状"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = content,
                onValueChange = { if (it.length <= 400) content = it; validationError = null },
                label = { Text(if (kind == GuideItemKind.PHRASE) "現地語フレーズ *" else "詳細内容 *") },
                minLines = 2,
                maxLines = 4,
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth()
            )

            if (kind == GuideItemKind.PHRASE) {
                OutlinedTextField(
                    value = pronunciation,
                    onValueChange = { if (it.length <= 160) pronunciation = it },
                    label = { Text("読み方・カタカナ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (kind == GuideItemKind.EMERGENCY) {
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { if (it.length <= 40) phoneNumber = it },
                    label = { Text("電話番号（任意・タップで発信画面へ）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                        when {
                            title.trim().isEmpty() -> validationError = "見出しを入力してください"
                            content.trim().isEmpty() -> validationError = "内容を入力してください"
                            else -> onSave(kind, title.trim(), content.trim(), pronunciation.trim(), phoneNumber.trim())
                        }
                    },
                    modifier = Modifier.testTag("guide_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

fun GuideItemKind.icon(): ImageVector = when (this) {
    GuideItemKind.EMERGENCY -> Icons.Rounded.Emergency
    GuideItemKind.PHRASE -> Icons.Rounded.Translate
    GuideItemKind.RULE -> Icons.Rounded.Gavel
    GuideItemKind.TIP -> Icons.Rounded.Lightbulb
}
