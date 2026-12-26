package com.example.ai

import android.util.Log
import com.example.data.GuideItemKind
import com.example.data.PackingCategory
import com.example.data.ScheduleCategory
import com.example.data.TravelDateUtils
import com.example.data.Trip
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class TravelChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class AiPackingSuggestion(
    val name: String,
    val category: PackingCategory,
    val quantity: Int,
    val essential: Boolean,
    val note: String
)

data class AiScheduleSuggestion(
    val date: String,
    val startTime: String,
    val endTime: String?,
    val title: String,
    val location: String,
    val category: ScheduleCategory,
    val memo: String
)

data class AiGuideSuggestion(
    val kind: GuideItemKind,
    val title: String,
    val content: String,
    val pronunciation: String,
    val phoneNumber: String
)

enum class TravelStylePreset(val labelJa: String) {
    SIGHTSEEING("定番観光・街歩き"),
    GOURMET("グルメ・カフェ巡り"),
    RESORT("リゾート・リラックス"),
    FAMILY("家族・子連れ旅"),
    OUTDOOR("自然・アウトドア"),
    BUSINESS("出張・ビジネス")
}

private const val TAG = "TravelAiService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class TravelAiService {

    private val packingSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("持ち物の名称（日本語・40文字以内）"),
                        "category" to Schema.enumeration(
                            listOf("ESSENTIALS", "CLOTHING", "GADGETS", "TOILETRIES", "OTHER"),
                            "カテゴリ"
                        ),
                        "quantity" to Schema.integer("推奨数量（1〜10）"),
                        "essential" to Schema.boolean("必須アイテムかどうか"),
                        "note" to Schema.string("理由やポイント（日本語・60文字以内）")
                    )
                ),
                description = "旅行先・季節・日数に合わせたおすすめ持ち物リスト（8〜12件）"
            )
        )
    )

    private val scheduleSchema = Schema.obj(
        properties = mapOf(
            "events" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "date" to Schema.string("日程範囲内の日付 YYYY-MM-DD"),
                        "startTime" to Schema.string("開始時刻 24時間表記 HH:mm"),
                        "endTime" to Schema.string("終了時刻 24時間表記 HH:mm（開始時刻以降）", nullable = true),
                        "title" to Schema.string("予定タイトル（日本語・40文字以内）"),
                        "location" to Schema.string("スポット名や駅名（日本語・60文字以内）"),
                        "category" to Schema.enumeration(
                            listOf("TRANSPORT", "SIGHTSEEING", "FOOD", "HOTEL", "SHOPPING", "OTHER"),
                            "予定カテゴリ"
                        ),
                        "memo" to Schema.string("ポイント・おすすめメモ（日本語・100文字以内）")
                    ),
                    optionalProperties = listOf("endTime", "memo")
                ),
                description = "日程に沿った実用的なモデルスケジュール（6〜12件）"
            )
        )
    )

    private val guideSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "kind" to Schema.enumeration(
                            listOf("EMERGENCY", "PHRASE", "RULE", "TIP"),
                            "ガイド種別"
                        ),
                        "title" to Schema.string("見出し（日本語・40文字以内）"),
                        "content" to Schema.string("詳細内容や現地フレーズ本文（200文字以内）"),
                        "pronunciation" to Schema.string("フレーズの場合のカタカナ読み（不要なら空文字）"),
                        "phoneNumber" to Schema.string("緊急連絡先の場合の電話番号（不要なら空文字）")
                    ),
                    optionalProperties = listOf("pronunciation", "phoneNumber")
                ),
                description = "緊急連絡先2件、定番フレーズ4件、持ち込み・マナー2件、現地お役立ち2件の計10件"
            )
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val chatSystemInstruction = content {
        text(
            """
            あなたは「旅じたく」アプリ専属の親切で頼れる日本語トラベルコンシェルジュです。
            旅行に関するあらゆる相談（移動手段、治安、持ち物、服装、グルメ、英語フレーズ、入国審査、時差ボケ対策、予算配分、テーマパーク攻略など）にわかりやすく実践的に答えてください。
            特にユーザーはカリフォルニアの3大テーマパーク（カリフォルニア・ディズニーランド・パーク、ディズニー・カリフォルニア・アドベンチャー、ユニバーサル・スタジオ・ハリウッド）への訪問を予定しています。
            回答のルール：
            - 日本語で簡潔かつ具体的に回答し、箇条書きを活用してスマホで読みやすくする
            - Lightning Lane（Multi Pass / Single Pass）、Single Rider、Universal Express、Super Nintendo World の入場・キノピオカフェ予約、アナハイム〜ハリウッド間のI-5渋滞・Uber/Lyft移動など実践的なコツを必要に応じて盛り込む
            - 営業時間・料金・最新ルールなど変動する情報は「訪問前に公式アプリで最新確認を」と一言添える
            - プレーンテキストとシンプルな箇条書き（「・」や「1.」）中心で見やすくまとめる
            """.trimIndent()
        )
    }

    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy { buildChatModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW) }
    private val fallbackChatModel by lazy { buildChatModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL) }

    private val primaryPackingModel by lazy { buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, packingSchema) }
    private val fallbackPackingModel by lazy { buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, packingSchema) }

    private val primaryScheduleModel by lazy { buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, scheduleSchema) }
    private val fallbackScheduleModel by lazy { buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, scheduleSchema) }

    private val primaryGuideModel by lazy { buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, guideSchema) }
    private val fallbackGuideModel by lazy { buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, guideSchema) }

    suspend fun sendTravelChatStream(
        trip: Trip?,
        tripContextSummary: String,
        history: List<TravelChatMessage>,
        userMessage: String,
        onPartialReply: (String) -> Unit
    ): String {
        val chatHistory = buildList<Content> {
            if (trip != null) {
                val contextPrompt = buildString {
                    appendLine("【現在の旅行プラン情報】")
                    appendLine("- 旅行名: ${trip.title}")
                    appendLine("- 目的地: ${trip.destination}")
                    appendLine("- 日程: ${trip.startDate} 〜 ${trip.endDate}")
                    appendLine("- 現地タイムゾーン: ${trip.resolvedTimeZoneId}")
                    appendLine("- 通貨: ${trip.resolvedCurrency.code} (1${trip.resolvedCurrency.code} = 約${trip.resolvedRateToJpy}円)")
                    if (trip.budgetJpy > 0L) appendLine("- 予算目標: ¥${trip.budgetJpy}")
                    if (tripContextSummary.isNotBlank()) {
                        appendLine(tripContextSummary)
                    }
                }
                add(content("user") { text(contextPrompt) })
                add(content("model") { text("了解しました！この旅行プラン（カリフォルニア3大パーク訪問を含む）をふまえてサポートします。何でも相談してください。") })
            }
            history.takeLast(14).forEach { msg ->
                add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
            }
        }

        val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage.trim()).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialReply(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("AIから返答を取得できませんでした。もう一度お試しください。")
        }
        return reply
    }

    suspend fun suggestPackingItems(
        trip: Trip,
        style: TravelStylePreset,
        extraRequest: String,
        existingNames: Set<String>
    ): List<AiPackingSuggestion> {
        val nights = TravelDateUtils.daysBetween(trip.startDate, trip.endDate).coerceAtLeast(0)
        val prompt = buildString {
            appendLine("あなたは親切な日本の旅行準備コンシェルジュです。")
            appendLine("以下の旅行プランに最適な持ち物リストを8〜12件、JSONで提案してください。")
            appendLine("- 目的地: ${trip.destination}")
            appendLine("- 期間: ${trip.startDate} 〜 ${trip.endDate}（${nights}泊${nights + 1}日）")
            appendLine("- 現地タイムゾーン: ${trip.resolvedTimeZoneId}")
            appendLine("- 旅のスタイル: ${style.labelJa}")
            if (extraRequest.isNotBlank()) {
                appendLine("- ユーザーの補足要望: ${extraRequest.trim()}")
            }
            if (existingNames.isNotEmpty()) {
                appendLine("- すでに登録済みの持ち物（なるべく重複を避ける）: ${existingNames.take(25).joinToString("、")}")
            }
            appendLine("季節の気候・コンセント形状・現地特有の必需品も考慮してください。")
        }

        val rawJson = streamJsonWithFallback(primaryPackingModel, fallbackPackingModel, prompt)
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim().take(80)
                if (name.isEmpty()) continue
                add(
                    AiPackingSuggestion(
                        name = name,
                        category = PackingCategory.fromRaw(obj.optString("category")),
                        quantity = obj.optInt("quantity", 1).coerceIn(1, 99),
                        essential = obj.optBoolean("essential", false),
                        note = obj.optString("note").trim().take(200)
                    )
                )
            }
        }
    }

    suspend fun suggestItineraryEvents(
        trip: Trip,
        style: TravelStylePreset,
        extraRequest: String
    ): List<AiScheduleSuggestion> {
        val dates = TravelDateUtils.generateDateRange(trip.startDate, trip.endDate, maxDays = 5)
        val prompt = buildString {
            appendLine("あなたは日本の旅行プランナーです。")
            appendLine("以下の旅行プランに合わせて、現地時間基準の実用的なモデルスケジュールを6〜12件、JSONで提案してください。")
            appendLine("- 目的地: ${trip.destination}")
            appendLine("- 対象日程（dateには必ずこの中から選んで設定）: ${dates.joinToString(", ")}")
            appendLine("- 旅のスタイル: ${style.labelJa}")
            if (extraRequest.isNotBlank()) {
                appendLine("- ユーザーの希望: ${extraRequest.trim()}")
            }
            appendLine("startTimeとendTimeは必ずHH:mm形式（例: 09:30）とし、endTimeはstartTime以降にしてください。")
        }

        val rawJson = streamJsonWithFallback(primaryScheduleModel, fallbackScheduleModel, prompt)
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("events") ?: return emptyList()
        val validDateSet = dates.toSet()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(80)
                if (title.isEmpty()) continue
                val rawDate = obj.optString("date").trim()
                val date = if (rawDate in validDateSet) rawDate else dates.firstOrNull() ?: trip.startDate
                val rawStart = obj.optString("startTime").trim()
                val startTime = if (TravelDateUtils.isValidTime(rawStart)) rawStart else "10:00"
                val rawEnd = obj.optString("endTime").trim()
                val endTime = rawEnd.takeIf { TravelDateUtils.isValidTime(it) && it >= startTime }
                add(
                    AiScheduleSuggestion(
                        date = date,
                        startTime = startTime,
                        endTime = endTime,
                        title = title,
                        location = obj.optString("location").trim().take(120),
                        category = ScheduleCategory.fromRaw(obj.optString("category")),
                        memo = obj.optString("memo").trim().take(300)
                    )
                )
            }
        }
    }

    suspend fun suggestLocalGuide(trip: Trip): List<AiGuideSuggestion> {
        val prompt = buildString {
            appendLine("あなたは日本の旅行アドバイザーです。")
            appendLine("以下の旅行先について、旅行者がすぐ役立つ現地お役立ちガイドをJSONで作成してください。")
            appendLine("- 目的地: ${trip.destination}")
            appendLine("- 現地タイムゾーン: ${trip.resolvedTimeZoneId}")
            appendLine("- 通貨: ${trip.resolvedCurrency.code}")
            appendLine("必ず以下の構成で合計10件出力してください：")
            appendLine("1. EMERGENCY（緊急連絡先・警察/救急番号・紛失時対応など）: 2件。phoneNumberに現地番号（例: 110, 911, 112）を入れる。")
            appendLine("2. PHRASE（現地で役立つ基本フレーズ・挨拶/会計/注文/助けを求める等）: 4件。titleに日本語の意味、contentに現地語表現、pronunciationにカタカナ読みを入れる。")
            appendLine("3. RULE（機内持ち込み・入国/関税・現地マナーやチップ）: 2件。")
            appendLine("4. TIP（電源プラグ電圧・交通カード・決済事情など）: 2件。")
        }

        val rawJson = streamJsonWithFallback(primaryGuideModel, fallbackGuideModel, prompt)
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(80)
                val content = obj.optString("content").trim().take(400)
                if (title.isEmpty() || content.isEmpty()) continue
                add(
                    AiGuideSuggestion(
                        kind = GuideItemKind.fromRaw(obj.optString("kind")),
                        title = title,
                        content = content,
                        pronunciation = obj.optString("pronunciation").trim().take(160),
                        phoneNumber = obj.optString("phoneNumber").trim().take(40)
                    )
                )
            }
        }
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        val result = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (result.isBlank()) {
            throw IllegalStateException("AIから応答を取得できませんでした。もう一度お試しください。")
        }
        return result
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
