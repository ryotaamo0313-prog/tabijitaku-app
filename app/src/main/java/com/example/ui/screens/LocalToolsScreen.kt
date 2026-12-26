package com.example.ui.screens

import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.TravelCurrencyUtils
import com.example.data.Trip
import com.example.ui.theme.OutfitDisplayFamily
import java.util.Locale
import kotlin.math.roundToLong

private enum class LocalToolSection(val labelJa: String) {
    TIP("チップ計算"),
    PHRASES("英会話・音声"),
    UNITS("単位・サイズ")
}

private enum class PhraseCategory(val labelJa: String) {
    PARK("パーク"),
    RESTAURANT("レストラン"),
    HOTEL("ホテル"),
    AIRPORT("空港・移動"),
    SHOPPING("買い物"),
    EMERGENCY("緊急")
}

private data class TravelEnglishPhrase(
    val id: String,
    val category: PhraseCategory,
    val japanese: String,
    val english: String,
    val kana: String
)

private val TRAVEL_PHRASES = listOf(
    // Park
    TravelEnglishPhrase("p1", PhraseCategory.PARK, "シングルライダーの列はどこですか？", "Where is the Single Rider entrance?", "ウェア イズ ザ シングル ライダー エントランス？"),
    TravelEnglishPhrase("p2", PhraseCategory.PARK, "写真を撮っていただけますか？", "Could you take a picture for us, please?", "クッジュ テイク ア ピクチャー フォー アス プリーズ？"),
    TravelEnglishPhrase("p3", PhraseCategory.PARK, "ライトニングレーンの入口はこちらですか？", "Is this the Lightning Lane entrance?", "イズ ディス ザ ライトニング レーン エントランス？"),
    TravelEnglishPhrase("p4", PhraseCategory.PARK, "モバイルオーダーの受け取りに来ました。", "I'm here to pick up my mobile order.", "アイム ヒア トゥ ピックアップ マイ モバイル オーダー"),
    TravelEnglishPhrase("p5", PhraseCategory.PARK, "次のパレード／ショーは何時ですか？", "What time is the next parade or show?", "ワット タイム イズ ザ ネクスト パレード オア ショー？"),
    TravelEnglishPhrase("p6", PhraseCategory.PARK, "トイレはどこですか？", "Excuse me, where is the restroom?", "エクスキューズ ミー、ウェア イズ ザ レストルーム？"),
    // Restaurant
    TravelEnglishPhrase("r1", PhraseCategory.RESTAURANT, "2名です。予約しています。", "Table for two, please. We have a reservation.", "テーブル フォー トゥー プリーズ。ウィ ハヴ ア レザベーション"),
    TravelEnglishPhrase("r2", PhraseCategory.RESTAURANT, "おすすめは何ですか？", "What do you recommend?", "ワット ドゥ ユー レコメンド？"),
    TravelEnglishPhrase("r3", PhraseCategory.RESTAURANT, "お会計をお願いします。", "Check, please.", "チェック プリーズ"),
    TravelEnglishPhrase("r4", PhraseCategory.RESTAURANT, "別々にお会計できますか？", "Could we split the bill, please?", "クッド ウィ スプリット ザ ビル プリーズ？"),
    TravelEnglishPhrase("r5", PhraseCategory.RESTAURANT, "残りを持ち帰る箱をもらえますか？", "Could I get a to-go box, please?", "クッド アイ ゲット ア トゥーゴー ボックス プリーズ？"),
    TravelEnglishPhrase("r6", PhraseCategory.RESTAURANT, "氷なしでお願いします。", "No ice, please.", "ノー アイス プリーズ"),
    // Hotel
    TravelEnglishPhrase("h1", PhraseCategory.HOTEL, "チェックインをお願いします。", "I'd like to check in, please.", "アイド ライク トゥ チェックイン プリーズ"),
    TravelEnglishPhrase("h2", PhraseCategory.HOTEL, "チェックイン前に荷物を預けられますか？", "Could you store our luggage before check-in?", "クッジュ ストア アワー ラゲージ ビフォー チェックイン？"),
    TravelEnglishPhrase("h3", PhraseCategory.HOTEL, "Wi-Fiのパスワードを教えてください。", "What is the Wi-Fi password?", "ワット イズ ザ ワイファイ パスワード？"),
    TravelEnglishPhrase("h4", PhraseCategory.HOTEL, "レイトチェックアウトは可能ですか？", "Is late check-out available?", "イズ レイト チェックアウト アヴェイラブル？"),
    TravelEnglishPhrase("h5", PhraseCategory.HOTEL, "タオルを追加でいただけますか？", "Could we get some extra towels, please?", "クッド ウィ ゲット サム エクストラ タオルズ プリーズ？"),
    // Airport & Transit
    TravelEnglishPhrase("a1", PhraseCategory.AIRPORT, "観光目的で〇日間滞在します。", "I'm here for sightseeing for five days.", "アイム ヒア フォー サイトシーイング フォー ファイヴ デイズ"),
    TravelEnglishPhrase("a2", PhraseCategory.AIRPORT, "Uber／配車アプリの乗り場はどこですか？", "Where is the rideshare pickup area?", "ウェア イズ ザ ライドシェア ピックアップ エリア？"),
    TravelEnglishPhrase("a3", PhraseCategory.AIRPORT, "この住所までお願いします。", "Could you take me to this address, please?", "クッジュ テイク ミー トゥ ディス アドレス プリーズ？"),
    // Shopping
    TravelEnglishPhrase("s1", PhraseCategory.SHOPPING, "別のサイズはありますか？", "Do you have this in a different size?", "ドゥ ユー ハヴ ディス イン ア ディファレント サイズ？"),
    TravelEnglishPhrase("s2", PhraseCategory.SHOPPING, "クレジットカードは使えますか？", "Do you accept credit cards?", "ドゥ ユー アクセプト クレジット カーズ？"),
    TravelEnglishPhrase("s3", PhraseCategory.SHOPPING, "レシートをいただけますか？", "May I have a receipt, please?", "メイ アイ ハヴ ア レシート プリーズ？"),
    // Emergency
    TravelEnglishPhrase("e1", PhraseCategory.EMERGENCY, "落とし物をしてしまいました。", "I lost my belongings. Where is Lost and Found?", "アイ ロスト マイ ビロンギングス。ウェア イズ ロスト アンド ファウンド？"),
    TravelEnglishPhrase("e2", PhraseCategory.EMERGENCY, "日本語を話せるスタッフはいますか？", "Is there anyone who speaks Japanese?", "イズ ゼア エニワン フー スピークス ジャパニーズ？"),
    TravelEnglishPhrase("e3", PhraseCategory.EMERGENCY, "具合が悪いです。助けてください。", "I don't feel well. Could you help me?", "アイ ドント フィール ウェル。クッジュ ヘルプ ミー？")
)

@Composable
fun LocalToolsScreen(
    trip: Trip,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableStateOf(LocalToolSection.TIP) }
    var ttsReady by remember { mutableStateOf(false) }
    var slowSpeech by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        ttsEngine = instance
        onDispose {
            instance?.stop()
            instance?.shutdown()
            ttsEngine = null
        }
    }

    fun speakEnglish(text: String) {
        val engine = ttsEngine
        if (engine != null && ttsReady) {
            engine.setSpeechRate(if (slowSpeech) 0.72f else 0.95f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "phrase_${text.hashCode()}")
        } else {
            onFeedback("音声エンジンを準備中です。少し待ってからお試しください。")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Section selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LocalToolSection.entries.forEach { sec ->
                FilterChip(
                    selected = selectedSection == sec,
                    onClick = { selectedSection = sec },
                    leadingIcon = {
                        Icon(
                            imageVector = when (sec) {
                                LocalToolSection.TIP -> Icons.Rounded.Calculate
                                LocalToolSection.PHRASES -> Icons.Rounded.RecordVoiceOver
                                LocalToolSection.UNITS -> Icons.Rounded.Straighten
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(sec.labelJa) },
                    modifier = Modifier.testTag("local_tool_section_${sec.name.lowercase()}")
                )
            }
        }

        when (selectedSection) {
            LocalToolSection.TIP -> TipCalculatorContent(trip = trip)
            LocalToolSection.PHRASES -> EnglishPhrasebookContent(
                slowSpeech = slowSpeech,
                onToggleSlow = { slowSpeech = !slowSpeech },
                onSpeak = ::speakEnglish,
                onCopied = { onFeedback("英語フレーズをコピーしました") }
            )
            LocalToolSection.UNITS -> UnitConverterContent()
        }
    }
}

@Composable
private fun TipCalculatorContent(trip: Trip) {
    val activeCurrency = remember(trip.currencyCode) {
        if (trip.resolvedCurrency.code == "JPY") TravelCurrencyUtils.optionFor("USD")
        else trip.resolvedCurrency
    }
    val rateToJpy = remember(trip.currencyCode, trip.exchangeRateToJpy) {
        if (trip.resolvedCurrency.code == "JPY") activeCurrency.defaultRateToJpy
        else trip.resolvedRateToJpy
    }

    var billInput by remember { mutableStateOf("60") }
    var tipPercent by remember { mutableIntStateOf(18) }
    var splitCount by remember { mutableIntStateOf(2) }

    val billAmount = billInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val tipAmount = billAmount * (tipPercent / 100.0)
    val totalAmount = billAmount + tipAmount
    val perPersonLocal = totalAmount / splitCount.coerceAtLeast(1)

    val tipJpy = (tipAmount * rateToJpy).roundToLong()
    val totalJpy = (totalAmount * rateToJpy).roundToLong()
    val perPersonJpy = (perPersonLocal * rateToJpy).roundToLong()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "tip_result_hero") {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (splitCount > 1) "1人あたり支払額（${splitCount}人割り勘）" else "お支払い合計",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "1 ${activeCurrency.code} ≈ ¥${rateToJpy.roundToLong()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${activeCurrency.symbol}${"%.2f".format(Locale.US, perPersonLocal)}",
                            style = MaterialTheme.typography.headlineLarge,
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.testTag("tip_per_person_result")
                        )
                        Text(
                            text = "約 ${TravelCurrencyUtils.formatJpy(perPersonJpy)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "チップ (${tipPercent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "${activeCurrency.symbol}${"%.2f".format(Locale.US, tipAmount)} (約${TravelCurrencyUtils.formatJpy(tipJpy)})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "全体合計",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "${activeCurrency.symbol}${"%.2f".format(Locale.US, totalAmount)} (約${TravelCurrencyUtils.formatJpy(totalJpy)})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        item(key = "tip_controls_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = billInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1 && filtered.length <= 10) {
                                billInput = filtered
                            }
                        },
                        label = { Text("会計金額（税前または合計・${activeCurrency.code}）") },
                        prefix = { Text("${activeCurrency.symbol} ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tip_bill_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("20", "45", "60", "85", "120").forEach { preset ->
                            FilterChip(
                                selected = billInput == preset,
                                onClick = { billInput = preset },
                                label = { Text("${activeCurrency.symbol}$preset") }
                            )
                        }
                    }

                    // Tip Percentage Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("チップ率", style = MaterialTheme.typography.labelLarge)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (tipPercent > 0) tipPercent -= 1 },
                                    modifier = Modifier.testTag("tip_percent_minus")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "チップ率を下げる", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = "${tipPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = OutfitDisplayFamily,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { if (tipPercent < 35) tipPercent += 1 },
                                    modifier = Modifier.testTag("tip_percent_plus")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "チップ率を上げる", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                15 to "15% 標準",
                                18 to "18% 飲食店",
                                20 to "20% 満足",
                                25 to "25% 特別"
                            ).forEach { (pct, label) ->
                                FilterChip(
                                    selected = tipPercent == pct,
                                    onClick = { tipPercent = pct },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    // Split People Stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("割り勘の人数", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "グループでの食事・Uber割り勘に便利",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (splitCount > 1) splitCount -= 1 },
                                modifier = Modifier.testTag("tip_split_minus")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "人数を減らす", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${splitCount}人",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { if (splitCount < 12) splitCount += 1 },
                                modifier = Modifier.testTag("tip_split_plus")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "人数を増やす", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item(key = "tip_etiquette_guide") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "アメリカ（カリフォルニア）チップ相場メモ",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• テーブル席レストラン：18〜20%（6名以上は自動加算 Gratuity の記載を要確認）\n" +
                            "• Uber / Lyft / タクシー：15〜20%\n" +
                            "• ホテルのベッドメイキング：$2〜5 / 泊（枕元やデスクにメモと一緒に）\n" +
                            "• パーク内カウンター・ファストフード：基本不要（0〜10%任意）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EnglishPhrasebookContent(
    slowSpeech: Boolean,
    onToggleSlow: () -> Unit,
    onSpeak: (String) -> Unit,
    onCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedCategory by remember { mutableStateOf<PhraseCategory?>(null) }
    var fullScreenPhrase by remember { mutableStateOf<TravelEnglishPhrase?>(null) }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) TRAVEL_PHRASES
        else TRAVEL_PHRASES.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "phrase_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = slowSpeech,
                        onClick = onToggleSlow,
                        leadingIcon = { Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (slowSpeech) "ゆっくり再生ON" else "ゆっくり再生") }
                    )
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("すべて (${TRAVEL_PHRASES.size})") }
                    )
                    PhraseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.labelJa) }
                        )
                    }
                }
            }
        }

        items(items = filtered, key = { it.id }) { phrase ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phrase_card_${phrase.id}")
            ) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = phrase.category.labelJa,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onSpeak(phrase.english) },
                                modifier = Modifier.testTag("phrase_speak_${phrase.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "英語を音声で読み上げる",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(phrase.english))
                                    onCopied()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "英語をコピー",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { fullScreenPhrase = phrase }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "大きく画面表示する",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = phrase.japanese,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    Text(
                        text = phrase.english,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    Text(
                        text = phrase.kana,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 10.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }

    fullScreenPhrase?.let { phrase ->
        Dialog(
            onDismissRequest = { fullScreenPhrase = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { fullScreenPhrase = null }
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                    IconButton(
                        onClick = { fullScreenPhrase = null },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "閉じる", tint = Color.White)
                    }
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text(
                            text = phrase.english,
                            style = MaterialTheme.typography.headlineLarge.copy(lineHeight = 42.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = phrase.japanese,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.White
                        ) {
                            IconButton(onClick = { onSpeak(phrase.english) }) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "読み上げる",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitConverterContent() {
    // Temperature: F <-> C
    var tempInput by remember { mutableStateOf("75") }
    var tempFtoC by remember { mutableStateOf(true) }
    val tempVal = tempInput.toDoubleOrNull()
    val tempConverted = tempVal?.let {
        if (tempFtoC) (it - 32.0) * 5.0 / 9.0 else (it * 9.0 / 5.0) + 32.0
    }

    // Distance: mi <-> km
    var distInput by remember { mutableStateOf("27") }
    var distMiToKm by remember { mutableStateOf(true) }
    val distVal = distInput.toDoubleOrNull()
    val distConverted = distVal?.let {
        if (distMiToKm) it * 1.60934 else it / 1.60934
    }

    // Weight: lb <-> kg
    var weightInput by remember { mutableStateOf("50") }
    var weightLbToKg by remember { mutableStateOf(true) }
    val weightVal = weightInput.toDoubleOrNull()
    val weightConverted = weightVal?.let {
        if (weightLbToKg) it * 0.453592 else it / 0.453592
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "unit_temp") {
            UnitConvertCard(
                title = "気温（華氏 ℉ ⇔ 摂氏 ℃）",
                input = tempInput,
                onInputChange = { tempInput = it },
                fromUnit = if (tempFtoC) "°F" else "°C",
                toUnit = if (tempFtoC) "°C" else "°F",
                resultText = tempConverted?.let { "%.1f".format(Locale.US, it) } ?: "—",
                onSwap = { tempFtoC = !tempFtoC },
                hint = "アナハイム目安：60°F=15.6°C（夜冷え）／ 75°F=23.9°C（快適）／ 90°F=32.2°C（真夏）"
            )
        }

        item(key = "unit_dist") {
            UnitConvertCard(
                title = "距離（マイル mi ⇔ キロ km）",
                input = distInput,
                onInputChange = { distInput = it },
                fromUnit = if (distMiToKm) "mi" else "km",
                toUnit = if (distMiToKm) "km" else "mi",
                resultText = distConverted?.let { "%.1f".format(Locale.US, it) } ?: "—",
                onSwap = { distMiToKm = !distMiToKm },
                hint = "パーク身長制限目安：40\"=102cm ／ 42\"=107cm ／ 46\"=117cm ／ 48\"=122cm"
            )
        }

        item(key = "unit_weight") {
            UnitConvertCard(
                title = "重さ・スーツケース（ポンド lb ⇔ kg）",
                input = weightInput,
                onInputChange = { weightInput = it },
                fromUnit = if (weightLbToKg) "lb" else "kg",
                toUnit = if (weightLbToKg) "kg" else "lb",
                resultText = weightConverted?.let { "%.1f".format(Locale.US, it) } ?: "—",
                onSwap = { weightLbToKg = !weightLbToKg },
                hint = "国際線預け荷物目安：50 lb ≈ 22.7 kg（エコノミー1個上限の定番）"
            )
        }

        item(key = "unit_sizes") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "アメリカ 靴・服サイズ早見表",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• レディース靴：US6=23cm / US7=24cm / US8=25cm / US9=26cm\n" +
                            "• メンズ靴：US8=26cm / US9=27cm / US10=28cm / US11=29cm\n" +
                            "• パークTシャツ・パーカー（USサイズ）：日本の1サイズ大きめ目安（US S ≈ 日本M、US M ≈ 日本L）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitConvertCard(
    title: String,
    input: String,
    onInputChange: (String) -> Unit,
    fromUnit: String,
    toUnit: String,
    resultText: String,
    onSwap: () -> Unit,
    hint: String
) {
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
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' || it == '-' }
                        if (cleaned.length <= 8) onInputChange(cleaned)
                    },
                    suffix = { Text(fromUnit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSwap) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "換算方向を切り替え",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = resultText,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = OutfitDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = toUnit,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
