package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatHotel
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatSightseeing
import com.example.ui.theme.CatTransport
import com.example.ui.theme.OceanTeal
import com.example.ui.theme.SageGreen
import com.example.ui.theme.Terracotta
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class TripThemeColor(val labelJa: String, val accent: Color) {
    TEAL("オーシャン", OceanTeal),
    TERRACOTTA("サンセット", Terracotta),
    INDIGO("インディゴ", AccentIndigo),
    SAGE("フォレスト", SageGreen),
    AMBER("アンバー", AccentAmber);

    companion object {
        fun fromRaw(raw: String): TripThemeColor =
            entries.firstOrNull { it.name == raw } ?: TEAL
    }
}

enum class PackingCategory(val labelJa: String) {
    ESSENTIALS("貴重品・書類"),
    CLOTHING("衣類"),
    GADGETS("デジタル機器"),
    TOILETRIES("洗面・常備薬"),
    OTHER("その他");

    companion object {
        fun fromRaw(raw: String): PackingCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ScheduleCategory(val labelJa: String, val color: Color) {
    TRANSPORT("移動", CatTransport),
    SIGHTSEEING("観光", CatSightseeing),
    FOOD("食事", CatFood),
    HOTEL("宿泊", CatHotel),
    SHOPPING("買い物", CatShopping),
    OTHER("その他", CatOther);

    companion object {
        fun fromRaw(raw: String): ScheduleCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PrepTiming(val labelJa: String, val shortLabelJa: String) {
    MONTH_BEFORE("1ヶ月前まで", "1ヶ月前"),
    WEEK_BEFORE("1週間前まで", "1週間前"),
    DAY_BEFORE("前日まで", "前日"),
    DEPARTURE_DAY("出発当日", "当日");

    companion object {
        fun fromRaw(raw: String): PrepTiming =
            entries.firstOrNull { it.name == raw } ?: WEEK_BEFORE
    }
}

enum class ExpenseCategory(val labelJa: String, val color: Color) {
    TRANSPORT("交通費", CatTransport),
    HOTEL("宿泊費", CatHotel),
    FOOD("食事", CatFood),
    SIGHTSEEING("観光・体験", CatSightseeing),
    SHOPPING("お土産・買物", CatShopping),
    OTHER("その他", CatOther);

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class BookingType(val labelJa: String, val color: Color) {
    FLIGHT("航空券", CatTransport),
    HOTEL("ホテル", CatHotel),
    TRAIN("鉄道・バス", OceanTeal),
    ACTIVITY("体験・入場券", CatSightseeing),
    RENTAL_CAR("レンタカー", AccentAmber),
    OTHER("その他予約", CatOther);

    companion object {
        fun fromRaw(raw: String): BookingType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class GuideItemKind(val labelJa: String) {
    EMERGENCY("緊急連絡先"),
    PHRASE("定番フレーズ"),
    RULE("持ち込み・マナー"),
    TIP("現地お役立ち");

    companion object {
        fun fromRaw(raw: String): GuideItemKind =
            entries.firstOrNull { it.name == raw } ?: TIP
    }
}

enum class JournalMood(val labelJa: String, val badgeColor: Color) {
    AMAZING("最高！", Terracotta),
    FUN("楽しい", OceanTeal),
    DELICIOUS("美味しい", AccentAmber),
    RELAXED("まったり", SageGreen),
    SURPRISED("驚き", AccentIndigo);

    companion object {
        fun fromRaw(raw: String): JournalMood =
            entries.firstOrNull { it.name == raw } ?: AMAZING
    }
}

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val inviteCode: String = "",
    val title: String = "",
    val destination: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val themeColor: String = TripThemeColor.TEAL.name,
    val timeZoneId: String = TravelTimeZoneUtils.JST_ID,
    val currencyCode: String = "JPY",
    val exchangeRateToJpy: Double = 1.0,
    val budgetJpy: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedTheme: TripThemeColor
        get() = TripThemeColor.fromRaw(themeColor)

    val resolvedTimeZoneId: String
        get() = TravelTimeZoneUtils.normalizeTimeZoneId(timeZoneId)

    val resolvedCurrency: CurrencyOption
        get() = TravelCurrencyUtils.optionFor(currencyCode)

    val resolvedRateToJpy: Double
        get() = if (resolvedCurrency.code == "JPY") 1.0
        else if (exchangeRateToJpy > 0.0) exchangeRateToJpy
        else resolvedCurrency.defaultRateToJpy

    val isShared: Boolean
        get() = memberUids.size > 1
}

@Keep
@IgnoreExtraProperties
data class PackingItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val name: String = "",
    val category: String = PackingCategory.OTHER.name,
    val quantity: Long = 1L,
    val prepared: Boolean = false,
    val packed: Boolean = false,
    val essential: Boolean = false,
    val assigneeName: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: PackingCategory
        get() = PackingCategory.fromRaw(category)

    val quantityInt: Int
        get() = quantity.toInt().coerceIn(1, 99)

    val isFullyDone: Boolean
        get() = prepared && packed
}

@Keep
@IgnoreExtraProperties
data class ScheduleEvent(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val date: String = "",
    val startTime: String = "09:00",
    val endTime: String = "",
    val timeZoneMode: String = ScheduleTimeZoneMode.LOCAL.name,
    val title: String = "",
    val location: String = "",
    val category: String = ScheduleCategory.SIGHTSEEING.name,
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: ScheduleCategory
        get() = ScheduleCategory.fromRaw(category)

    val resolvedTimeZoneMode: ScheduleTimeZoneMode
        get() = ScheduleTimeZoneMode.fromRaw(timeZoneMode)
}

@Keep
@IgnoreExtraProperties
data class PrepTask(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val title: String = "",
    val timing: String = PrepTiming.WEEK_BEFORE.name,
    val completed: Boolean = false,
    val assigneeName: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedTiming: PrepTiming
        get() = PrepTiming.fromRaw(timing)
}

@Keep
@IgnoreExtraProperties
data class ExpenseItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.FOOD.name,
    val amount: Double = 0.0,
    val currencyCode: String = "JPY",
    val amountJpy: Long = 0L,
    val paidBy: String = "",
    val splitCount: Long = 1L,
    val date: String = "",
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCategory: ExpenseCategory
        get() = ExpenseCategory.fromRaw(category)

    val splitCountInt: Int
        get() = splitCount.toInt().coerceIn(1, 20)
}

@Keep
@IgnoreExtraProperties
data class BookingItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val type: String = BookingType.FLIGHT.name,
    val title: String = "",
    val provider: String = "",
    val confirmationCode: String = "",
    val date: String = "",
    val time: String = "",
    val endDate: String = "",
    val location: String = "",
    val seatOrRoom: String = "",
    val memo: String = "",
    val localImagePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedType: BookingType
        get() = BookingType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class GuideItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val kind: String = GuideItemKind.TIP.name,
    val title: String = "",
    val content: String = "",
    val pronunciation: String = "",
    val phoneNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedKind: GuideItemKind
        get() = GuideItemKind.fromRaw(kind)
}

@Keep
@IgnoreExtraProperties
data class ParkPlanItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val parkId: String = CaliforniaParkId.DLR.name,
    val spotId: String = "",
    val status: String = ParkPlanStatus.WANT.name,
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedPark: CaliforniaParkId
        get() = CaliforniaParkId.fromRaw(parkId)

    val resolvedStatus: ParkPlanStatus
        get() = ParkPlanStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val date: String = "",
    val title: String = "",
    val location: String = "",
    val rating: Long = 5L,
    val mood: String = JournalMood.AMAZING.name,
    val content: String = "",
    val localImagePath: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMood: JournalMood
        get() = JournalMood.fromRaw(mood)

    val ratingInt: Int
        get() = rating.toInt().coerceIn(1, 5)
}

enum class PresencePlatform(val labelJa: String) {
    ANDROID("Android"),
    WEB_IOS("iPhone・Web"),
    WEB("Web");

    companion object {
        fun fromRaw(raw: String): PresencePlatform =
            entries.firstOrNull { it.name == raw } ?: ANDROID
    }
}

@Keep
@IgnoreExtraProperties
data class MemberPresence(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val platform: String = PresencePlatform.ANDROID.name,
    val online: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
) {
    val resolvedPlatform: PresencePlatform
        get() = PresencePlatform.fromRaw(platform)

    fun isActiveNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val seenMs = lastSeenAt?.toDate()?.time ?: return false
        return (nowMillis - seenMs) <= 3L * 60L * 1000L
    }

    fun formatLastSeenJa(nowMillis: Long = System.currentTimeMillis()): String {
        val seenMs = lastSeenAt?.toDate()?.time ?: return "参加済み"
        val diffSec = ((nowMillis - seenMs) / 1000L).coerceAtLeast(0L)
        return when {
            online && diffSec <= 180L -> "オンライン"
            diffSec < 60L -> "たった今"
            diffSec < 3600L -> "${diffSec / 60L}分前"
            diffSec < 86400L -> "${diffSec / 3600L}時間前"
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = seenMs }
                String.format(
                    Locale.JAPAN,
                    "%d/%d %02d:%02d",
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH),
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE)
                )
            }
        }
    }
}

/**
 * API-24-safe date & time formatting and calculation helpers for YYYY-MM-DD and HH:mm strings.
 */
object TravelDateUtils {
    private val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val TIME_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    private val WEEKDAYS_JA = arrayOf("日", "月", "火", "水", "木", "金", "土")

    fun isValidDate(date: String): Boolean = DATE_REGEX.matches(date)

    fun isValidTime(time: String): Boolean = TIME_REGEX.matches(time)

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatCalendar(cal)
    }

    fun addDays(isoDate: String, days: Int): String {
        val cal = parseCalendar(isoDate) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatCalendar(cal)
    }

    fun millisToIsoUtc(epochMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epochMillis
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun isoToUtcMillis(isoDate: String): Long? {
        val parts = isoDate.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun generateDateRange(startIso: String, endIso: String, maxDays: Int = 31): List<String> {
        val start = parseCalendar(startIso) ?: return emptyList()
        val end = parseCalendar(endIso) ?: return listOf(startIso)
        if (end.before(start)) return listOf(startIso)
        val result = mutableListOf<String>()
        val cursor = start.clone() as Calendar
        var count = 0
        while (!cursor.after(end) && count < maxDays) {
            result.add(formatCalendar(cursor))
            cursor.add(Calendar.DAY_OF_MONTH, 1)
            count++
        }
        return result
    }

    fun daysBetween(fromIso: String, toIso: String): Int {
        val fromMs = isoToUtcMillis(fromIso) ?: return 0
        val toMs = isoToUtcMillis(toIso) ?: return 0
        return ((toMs - fromMs) / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun formatShortMonthDay(isoDate: String): String {
        val cal = parseCalendar(isoDate) ?: return isoDate
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val weekday = WEEKDAYS_JA[cal.get(Calendar.DAY_OF_WEEK) - 1]
        return "$month/$day($weekday)"
    }

    fun formatFullJapaneseDate(isoDate: String): String {
        val cal = parseCalendar(isoDate) ?: return isoDate
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val weekday = WEEKDAYS_JA[cal.get(Calendar.DAY_OF_WEEK) - 1]
        return "${year}年${month}月${day}日($weekday)"
    }

    fun formatTripPeriod(startIso: String, endIso: String): String {
        val nights = daysBetween(startIso, endIso).coerceAtLeast(0)
        val days = nights + 1
        val spanLabel = if (nights == 0) "日帰り" else "${nights}泊${days}日"
        return "${formatShortMonthDay(startIso)} 〜 ${formatShortMonthDay(endIso)}・$spanLabel"
    }

    fun countdownBadgeText(startIso: String, endIso: String): String {
        val today = todayIso()
        val untilStart = daysBetween(today, startIso)
        val untilEnd = daysBetween(today, endIso)
        return when {
            untilStart > 0 -> "出発まであと${untilStart}日"
            untilStart == 0 -> "本日出発！"
            untilEnd >= 0 -> "旅行 ${(-untilStart) + 1}日目"
            else -> "旅行完了"
        }
    }

    fun formatDurationJa(startTime: String, endTime: String): String? {
        if (!isValidTime(startTime) || !isValidTime(endTime)) return null
        val startMin = toMinutes(startTime)
        val endMin = toMinutes(endTime)
        val diff = endMin - startMin
        if (diff <= 0) return null
        val hours = diff / 60
        val mins = diff % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}時間${mins}分"
            hours > 0 -> "${hours}時間"
            else -> "${mins}分"
        }
    }

    fun formatHourMinute(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun parseHourMinute(time: String): Pair<Int, Int> {
        val parts = time.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h to m
    }

    fun toLocalTriggerMillis(isoDate: String, hour: Int, minute: Int): Long? {
        val cal = parseCalendar(isoDate) ?: return null
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun toMinutes(time: String): Int {
        val (h, m) = parseHourMinute(time)
        return h * 60 + m
    }

    private fun parseCalendar(isoDate: String): Calendar? {
        if (!isValidDate(isoDate)) return null
        val parts = isoDate.split("-")
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
    }

    private fun formatCalendar(cal: Calendar): String =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
}
