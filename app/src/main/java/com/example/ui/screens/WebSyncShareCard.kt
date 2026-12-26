package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.IosFileShareHelper
import com.example.data.Trip
import com.example.ui.theme.OutfitDisplayFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL

private const val WEB_PREFS_NAME = "tabijitaku_web_share"
private const val KEY_WEB_APP_URL = "web_app_base_url_v2"
private const val FIREBASE_PROJECT_ID = "gen-lang-client-0967786542"
private const val FIREBASE_DEPLOY_CMD = "firebase deploy --only hosting --project gen-lang-client-0967786542"

sealed interface WebUrlCheckState {
    data object Idle : WebUrlCheckState
    data object Checking : WebUrlCheckState
    data class Live(val resolvedUrl: String, val isTabijitakuPage: Boolean) : WebUrlCheckState
    data class SiteNotFound(val detail: String) : WebUrlCheckState
    data class Error(val message: String) : WebUrlCheckState
}

private fun normalizeWebBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isBlank()) return ""
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private suspend fun checkWebAppReachability(rawUrl: String): WebUrlCheckState = withContext(Dispatchers.IO) {
    val normalized = normalizeWebBaseUrl(rawUrl)
    if (normalized.isBlank()) {
        return@withContext WebUrlCheckState.Error("公開済みWeb版のURLを入力してください。")
    }
    var conn: HttpURLConnection? = null
    try {
        val url = URL("$normalized/")
        conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", "Tabijitaku-Android/1.0")
        }
        val code = conn.responseCode
        val stream = if (code in 200..399) conn.inputStream else conn.errorStream
        val bodySnippet = if (stream != null) {
            BufferedInputStream(stream).use { input ->
                val buf = ByteArray(16 * 1024)
                val read = input.read(buf)
                if (read > 0) String(buf, 0, read, Charsets.UTF_8) else ""
            }
        } else {
            ""
        }

        val lower = bodySnippet.lowercase()
        val isSiteNotFoundBody =
            lower.contains("site not found") ||
                lower.contains("you haven't deployed an app yet") ||
                lower.contains("there isn't a github pages site here")

        when {
            code == 404 || isSiteNotFoundBody -> WebUrlCheckState.SiteNotFound(
                detail = "HTTP $code（Site Not Found / 未公開）を検知しました。"
            )
            code in 200..299 -> {
                val isTabijitaku = bodySnippet.contains("tabijitaku-pwa") || bodySnippet.contains("旅じたく")
                WebUrlCheckState.Live(
                    resolvedUrl = conn.url?.toString()?.trimEnd('/') ?: normalized,
                    isTabijitakuPage = isTabijitaku
                )
            }
            else -> WebUrlCheckState.Error("HTTP $code が返されました。URLが正しいかご確認ください。")
        }
    } catch (e: Exception) {
        WebUrlCheckState.Error("接続できませんでした：${e.localizedMessage ?: "ネットワークまたはURLをご確認ください"}")
    } finally {
        conn?.disconnect()
    }
}

@Composable
fun WebRealtimeSyncCard(
    trip: Trip,
    isOwner: Boolean,
    onGenerateInviteCode: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences(WEB_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var webBaseUrl by remember {
        mutableStateOf(prefs.getString(KEY_WEB_APP_URL, "").orEmpty())
    }
    var checkState by remember { mutableStateOf<WebUrlCheckState>(WebUrlCheckState.Idle) }
    var showGuideDialog by remember { mutableStateOf(false) }

    val cleanBaseUrl = remember(webBaseUrl) { normalizeWebBaseUrl(webBaseUrl) }
    val inviteJoinUrl = remember(cleanBaseUrl, trip.inviteCode) {
        if (cleanBaseUrl.isBlank()) ""
        else if (trip.inviteCode.isNotBlank()) "$cleanBaseUrl/?invite=${trip.inviteCode}"
        else "$cleanBaseUrl/"
    }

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
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "① Web版（PWA）でリアルタイム同期",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Web版を公開するとiPhoneのSafariからAndroidとリアルタイム共同編集できます",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = webBaseUrl,
                onValueChange = { next ->
                    webBaseUrl = next
                    checkState = WebUrlCheckState.Idle
                    prefs.edit().putString(KEY_WEB_APP_URL, next.trim()).apply()
                },
                label = { Text("公開済みWeb版のURL") },
                placeholder = { Text("例：https://ユーザー名.github.io/リポジトリ名") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ios_web_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (cleanBaseUrl.isBlank()) {
                            onFeedback("先に公開済みWeb版のURLを入力してください")
                            return@OutlinedButton
                        }
                        scope.launch {
                            checkState = WebUrlCheckState.Checking
                            checkState = checkWebAppReachability(cleanBaseUrl)
                        }
                    },
                    enabled = checkState !is WebUrlCheckState.Checking && cleanBaseUrl.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("check_web_url_button")
                ) {
                    if (checkState is WebUrlCheckState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("接続を確認")
                }

                OutlinedButton(
                    onClick = { showGuideDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_web_publish_guide_button")
                ) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("公開・設定ガイド")
                }
            }

            AnimatedVisibility(visible = checkState !is WebUrlCheckState.Idle && checkState !is WebUrlCheckState.Checking) {
                when (val st = checkState) {
                    is WebUrlCheckState.Live -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (st.isTabijitakuPage) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (st.isTabijitakuPage) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (st.isTabijitakuPage) {
                                        "公開確認済み！「旅じたく Web版」が正しく開けることを確認しました。"
                                    } else {
                                        "URLには接続できましたが、「旅じたく Web版」ではないページが返されました。URLをご確認ください。"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    is WebUrlCheckState.SiteNotFound -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${st.detail}\nまだWeb版がこのURLへ公開されていません。「公開・設定ガイド」の手順で公開してから共有してください。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    is WebUrlCheckState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = st.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            }

            if (trip.inviteCode.isBlank()) {
                if (isOwner) {
                    OutlinedButton(
                        onClick = onGenerateInviteCode,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ios_web_generate_code_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("招待コードを発行して参加リンクを作成")
                    }
                } else {
                    Text(
                        text = "招待コードは旅行の作成者のみ発行できます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (inviteJoinUrl.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "招待コード：${trip.inviteCode}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = inviteJoinUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            val canShareUrl = cleanBaseUrl.isNotBlank() && checkState !is WebUrlCheckState.SiteNotFound
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(inviteJoinUrl))
                        onFeedback("Web版の同期リンクをコピーしました")
                    },
                    enabled = canShareUrl,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_ios_web_url_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("URLコピー")
                }

                Button(
                    onClick = {
                        val codeLine = if (trip.inviteCode.isNotBlank()) "\n招待コード：${trip.inviteCode}" else ""
                        val body = "「旅じたく」で旅行プラン「${trip.title}（${trip.destination}）」を共有しました！\niPhoneのSafariで以下のWeb版リンクを開いてGoogleログインするとリアルタイムで一緒に編集できます。\n$inviteJoinUrl$codeLine"
                        IosFileShareHelper.sharePlainText(
                            context = context,
                            chooserTitle = "iPhone用Web版リンクを送信",
                            subject = "【旅じたく】${trip.title} のWeb同期リンク",
                            body = body
                        ).onFailure { err ->
                            onFeedback(err.message ?: "リンク共有に失敗しました")
                        }
                    },
                    enabled = canShareUrl,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_ios_web_url_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("LINE等で送る")
                }
            }

            if (cleanBaseUrl.isNotBlank() && checkState is WebUrlCheckState.Idle) {
                Text(
                    text = "※ 送る前に「接続を確認」を押すと、Site Not Found を未然に防げます。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showGuideDialog) {
        WebPublishGuideDialog(
            onCopy = { value, label ->
                clipboard.setText(AnnotatedString(value))
                onFeedback("${label}をコピーしました")
            },
            onDismiss = { showGuideDialog = false }
        )
    }
}

@Composable
private fun WebPublishGuideDialog(
    onCopy: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Web版の公開・初回設定ガイド",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Web版（web/フォルダ一式）は無料で公開できます。公開後、Android版とiPhoneでリアルタイム共同編集が可能になります。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "方法A：GitHub Pages 自動公開（PC不要・おすすめ）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "1. AI StudioのGitHub連携からリポジトリへ同期\n2. GitHubの Settings → Pages → Source を「GitHub Actions」に設定\n3. 自動公開後、https://<ユーザー名>.github.io/<リポジトリ名> を入力して「接続を確認」",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "方法B：Firebase Hosting（PC / CLI向け）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = FIREBASE_DEPLOY_CMD,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                        OutlinedButton(
                            onClick = { onCopy(FIREBASE_DEPLOY_CMD, "デプロイコマンド") },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("コマンドをコピー")
                        }
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "初回だけ必要な Firebase Console 設定（コード編集不要）",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "① Firebase Console（プロジェクト：$FIREBASE_PROJECT_ID）で「プロジェクトの設定 → マイアプリ → ウェブアプリを追加」\n② 公開したWeb版を開き、表示された設定コードをそのまま画面へ貼り付け\n③「Authentication → 設定 → 承認済みドメイン」に公開ドメインを追加\n④ ログイン後、Web版右上の「🔗 同行者リンク」をLINEで送ると、同行者は設定なしで即同期できます！",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { onCopy(FIREBASE_PROJECT_ID, "FirebaseプロジェクトID") },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("プロジェクトIDをコピー")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("閉じる")
            }
        }
    )
}
