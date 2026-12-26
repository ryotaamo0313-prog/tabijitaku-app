package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Trip
import com.example.data.TripExportSnapshot
import com.example.ui.theme.OutfitDisplayFamily

private enum class SharingSheetTab(val labelJa: String) {
    IPHONE("iPhone・LINE共有"),
    ANDROID_SYNC("招待コード")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSharingSheet(
    trip: Trip,
    currentUserId: String,
    exportSnapshot: TripExportSnapshot,
    onGenerateInviteCode: () -> Unit,
    onJoinByCode: (String) -> Unit,
    onLeaveTrip: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isOwner = trip.ownerUid == currentUserId
    var selectedTab by remember { mutableStateOf(SharingSheetTab.IPHONE) }
    var joinCodeInput by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("同行者と共有・連携", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "iPhoneの家族・友人へのしおり・カレンダー送信と、Android同士のリアルタイム同期に対応しています。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SharingSheetTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(idx, SharingSheetTab.entries.size),
                        modifier = Modifier.testTag("sharing_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.labelJa, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (selectedTab == SharingSheetTab.IPHONE) {
                IosCompanionShareContent(
                    snapshot = exportSnapshot,
                    isOwner = isOwner,
                    onGenerateInviteCode = onGenerateInviteCode,
                    onFeedback = onCopiedMessage
                )
            } else {
            // Invite Code Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "この旅行の招待コード",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    if (trip.inviteCode.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = trip.inviteCode,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = OutfitDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(trip.inviteCode))
                                        onCopiedMessage("招待コード「${trip.inviteCode}」をコピーしました")
                                    },
                                    modifier = Modifier.testTag("copy_invite_code_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "コードをコピー")
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = "「旅じたく」で旅行プラン「${trip.title}（${trip.destination}）」を共有しました！\nアプリの共有画面から招待コードを入力して参加してください。\n招待コード：${trip.inviteCode}"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "招待コードを共有"))
                                    },
                                    modifier = Modifier.testTag("share_invite_code_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "招待コードを共有")
                                }
                            }
                        }
                        if (isOwner) {
                            TextButton(onClick = onGenerateInviteCode) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("招待コードを再発行する")
                            }
                        }
                    } else if (isOwner) {
                        Text(
                            text = "招待コードを発行して家族や友人に送ると、すぐにこの旅行プランを一緒に編集できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Button(
                            onClick = onGenerateInviteCode,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_invite_code_button")
                        ) {
                            Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("招待コードを発行する")
                        }
                    } else {
                        Text(
                            text = "招待コードは旅行の作成者のみ発行できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Current Members List
            Text(
                text = "参加中のメンバー（${trip.memberUids.size}名）",
                style = MaterialTheme.typography.titleSmall
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                trip.memberUids.forEach { uid ->
                    val name = trip.memberNames[uid]?.takeIf { it.isNotBlank() }
                        ?: if (uid == currentUserId) "あなた" else "メンバー"
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(7.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (uid == currentUserId) "$name（あなた）" else name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (uid == trip.ownerUid) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "作成者",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isOwner) {
                OutlinedButton(
                    onClick = onLeaveTrip,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("この共有旅行から退出する")
                }
            }

            HorizontalDivider()

            // Join another trip by invite code
            Text("別の旅行に招待コードで参加", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { if (it.length <= 10) joinCodeInput = it.uppercase() },
                    placeholder = { Text("例：K7M2P9") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_invite_code_input")
                )
                Button(
                    onClick = { onJoinByCode(joinCodeInput) },
                    enabled = joinCodeInput.trim().length >= 6,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("join_invite_code_button")
                ) {
                    Text("参加")
                }
            }
            }
        }
    }
}
