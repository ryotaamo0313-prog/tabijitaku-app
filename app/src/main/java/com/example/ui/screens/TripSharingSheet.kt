package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MemberPresence
import com.example.data.Trip
import com.example.data.TripExportSnapshot
import com.example.ui.theme.OutfitDisplayFamily

private enum class SharingSheetTab(val labelJa: String) {
    ANDROID_SYNC("メンバー・招待"),
    IPHONE("iPhone・LINE共有")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSharingSheet(
    trip: Trip,
    currentUserId: String,
    currentUserDisplayName: String?,
    currentUserEmail: String?,
    memberPresence: List<MemberPresence>,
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
    var selectedTab by remember { mutableStateOf(SharingSheetTab.ANDROID_SYNC) }
    var joinCodeInput by remember { mutableStateOf("") }

    val presenceByUid = remember(memberPresence) {
        memberPresence.associateBy { it.uid.ifBlank { it.id } }
    }
    val onlineCount = trip.memberUids.count { uid ->
        uid == currentUserId || presenceByUid[uid]?.isActiveNow() == true
    }
    val myDisplayName = currentUserDisplayName?.takeIf { it.isNotBlank() }
        ?: trip.memberNames[currentUserId]?.takeIf { it.isNotBlank() }
        ?: "ログイン中ユーザー"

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
                    Text("共有メンバー・連携", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "誰がログインして共有中かをリアルタイムで確認できます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Always-visible logged-in account & sharing status banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sharing_logged_in_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ログイン中：$myDisplayName",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!currentUserEmail.isNullOrBlank()) {
                            Text(
                                text = currentUserEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "共有 ${trip.memberUids.size}名・接続中 ${onlineCount}名",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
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
                // Current Members & Live Login Status List
                Text(
                    text = "共有中のメンバー（${trip.memberUids.size}名・オンライン ${onlineCount}名）",
                    style = MaterialTheme.typography.titleSmall
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.memberUids.forEach { uid ->
                        val presence = presenceByUid[uid]
                        val isMe = uid == currentUserId
                        val isOnline = isMe || presence?.isActiveNow() == true
                        val name = presence?.displayName?.takeIf { it.isNotBlank() }
                            ?: trip.memberNames[uid]?.takeIf { it.isNotBlank() }
                            ?: if (isMe) myDisplayName else "メンバー"
                        val email = presence?.email?.takeIf { it.isNotBlank() }
                            ?: if (isMe) currentUserEmail.orEmpty() else ""
                        val platformLabel = when {
                            presence != null -> presence.resolvedPlatform.labelJa
                            isMe -> "Android"
                            else -> ""
                        }
                        val statusLabel = when {
                            isMe -> "オンライン（ログイン中）"
                            presence != null -> {
                                if (presence.isActiveNow()) "オンライン" else "最終利用：${presence.formatLastSeenJa()}"
                            }
                            else -> "参加済み（オフライン）"
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isOnline) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isOnline) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shared_member_row_$uid")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isOnline) Color(0xFF22C55E)
                                                else MaterialTheme.colorScheme.outlineVariant
                                            )
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isMe) "$name（あなた）" else name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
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
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (email.isNotBlank()) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isOnline) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isOnline) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (platformLabel.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = platformLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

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

