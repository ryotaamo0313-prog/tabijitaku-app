package com.example.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class ScheduleTimeZoneMode(val labelJa: String, val shortLabelJa: String) {
    LOCAL("現地時間", "現地"),
    JST("日本時間", "日本");

    companion object {
        fun fromRaw(raw: String): ScheduleTimeZoneMode =
            entries.firstOrNull { it.name == raw } ?: LOCAL
    }
}

enum class TimelineClockView(val labelJa: String) {
    DUAL("両方表示"),
    LOCAL("現地時間"),
    JST("日本時間")
}

data class DestinationTimeZoneOption(
    val id: String,
    val cityLabelJa: String,
    val regionLabelJa: String,
    val keywords: String
)

data class ConvertedDateTime(
    val dateIso: String,
    val timeHm: String,
    val dayDelta: Int,
    val epochMillis: Long
)

data class DualClockSnapshot(
    val localCityLabel: String,
    val localTime: String,
    val localShortDate: String,
    val jstTime: String,
    val jstShortDate: String,
    val jstDayDeltaFromLocal: Int,
    val diffLabelJa: String,
    val hasTimeDiff: Boolean
)

data class ResolvedScheduleTimes(
    val event: ScheduleEvent,
    val localDateIso: String,
    val localStartTime: String,
    val localEndTime: String?,
    val localEndDayDelta: Int,
    val jstDateIso: String,
    val jstStartTime: String,
    val jstEndTime: String?,
    val jstEndDayDelta: Int,
    val jstDayDeltaFromLocal: Int,
    val startEpochMillis: Long
)

object TravelTimeZoneUtils {
    const val JST_ID = "Asia/Tokyo"
    private val TZ_ID_REGEX = Regex("^[A-Za-z0-9_/+\\-]+$")
    private val jstTimeZone: TimeZone = TimeZone.getTimeZone(JST_ID)

    val popularTimeZones: List<DestinationTimeZoneOption> = listOf(
        DestinationTimeZoneOption("Asia/Tokyo", "日本（東京・大阪・札幌）", "国内", "日本 東京 大阪 京都 沖縄 北海道 jst tokyo japan"),
        DestinationTimeZoneOption("Asia/Seoul", "韓国（ソウル・釜山）", "アジア", "韓国 ソウル 釜山 seoul korea"),
        DestinationTimeZoneOption("Asia/Taipei", "台湾（台北・高雄）", "アジア", "台湾 台北 高雄 taipei taiwan"),
        DestinationTimeZoneOption("Asia/Hong_Kong", "香港・マカオ", "アジア", "香港 マカオ hong kong"),
        DestinationTimeZoneOption("Asia/Shanghai", "中国（上海・北京）", "アジア", "中国 上海 北京 shanghai beijing"),
        DestinationTimeZoneOption("Asia/Singapore", "シンガポール", "アジア", "シンガポール singapore"),
        DestinationTimeZoneOption("Asia/Bangkok", "タイ（バンコク）", "アジア", "タイ バンコク プーケット bangkok thailand"),
        DestinationTimeZoneOption("Asia/Ho_Chi_Minh", "ベトナム（ホーチミン・ハノイ）", "アジア", "ベトナム ホーチミン ハノイ ダナン vietnam"),
        DestinationTimeZoneOption("Asia/Makassar", "インドネシア（バリ島）", "アジア", "バリ インドネシア bali indonesia"),
        DestinationTimeZoneOption("Asia/Manila", "フィリピン（マニラ・セブ）", "アジア", "フィリピン マニラ セブ manila cebu"),
        DestinationTimeZoneOption("Pacific/Guam", "グアム・サイパン", "ビーチ・オセアニア", "グアム サイパン guam"),
        DestinationTimeZoneOption("Pacific/Honolulu", "ハワイ（ホノルル）", "ハワイ・北米", "ハワイ ホノルル オアフ マウイ hawaii honolulu"),
        DestinationTimeZoneOption("America/Los_Angeles", "アメリカ西海岸（ロサンゼルス）", "ハワイ・北米", "アメリカ ロサンゼルス サンフランシスコ シアトル ラスベガス la pst pdt"),
        DestinationTimeZoneOption("America/Vancouver", "カナダ西海岸（バンクーバー）", "ハワイ・北米", "カナダ バンクーバー vancouver canada"),
        DestinationTimeZoneOption("America/New_York", "アメリカ東海岸（ニューヨーク）", "ハワイ・北米", "アメリカ ニューヨーク ボストン マイアミ nyc est edt"),
        DestinationTimeZoneOption("Europe/London", "イギリス（ロンドン）", "ヨーロッパ", "イギリス ロンドン london uk gmt bst"),
        DestinationTimeZoneOption("Europe/Paris", "フランス（パリ）", "ヨーロッパ", "フランス パリ paris france cet"),
        DestinationTimeZoneOption("Europe/Rome", "イタリア（ローマ・ミラノ）", "ヨーロッパ", "イタリア ローマ ミラノ ヴェネツィア rome italy"),
        DestinationTimeZoneOption("Europe/Berlin", "ドイツ（ベルリン・ミュンヘン）", "ヨーロッパ", "ドイツ ベルリン フランクフルト berlin germany"),
        DestinationTimeZoneOption("Europe/Madrid", "スペイン（マドリード・バルセロナ）", "ヨーロッパ", "スペイン マドリード バルセロナ spain madrid"),
        DestinationTimeZoneOption("Europe/Zurich", "スイス（チューリッヒ）", "ヨーロッパ", "スイス チューリッヒ zurich switzerland"),
        DestinationTimeZoneOption("Australia/Sydney", "オーストラリア（シドニー・メルボルン）", "ビーチ・オセアニア", "オーストラリア シドニー メルボルン sydney australia"),
        DestinationTimeZoneOption("Australia/Brisbane", "オーストラリア（ケアンズ・ゴールドコースト）", "ビーチ・オセアニア", "ケアンズ ゴールドコースト ブリスベン brisbane cairns"),
        DestinationTimeZoneOption("Pacific/Auckland", "ニュージーランド（オークランド）", "ビーチ・オセアニア", "ニュージーランド オークランド auckland nz"),
        DestinationTimeZoneOption("Asia/Dubai", "アラブ首長国連邦（ドバイ）", "中東", "ドバイ アブダビ dubai uae")
    )

    fun isValidTimeZoneId(id: String): Boolean =
        id.length in 1..64 && TZ_ID_REGEX.matches(id)

    fun normalizeTimeZoneId(id: String?): String =
        if (!id.isNullOrBlank() && isValidTimeZoneId(id)) id else JST_ID

    fun labelForTimeZone(timeZoneId: String): String {
        val normalized = normalizeTimeZoneId(timeZoneId)
        popularTimeZones.firstOrNull { it.id == normalized }?.let { return it.cityLabelJa }
        return normalized.substringAfterLast('/').replace('_', ' ')
    }

    fun shortCityLabel(timeZoneId: String): String {
        val full = labelForTimeZone(timeZoneId)
        val insideParens = full.substringAfter("（", "").substringBefore("）", "")
        return when {
            insideParens.isNotBlank() -> insideParens.substringBefore("・")
            else -> full
        }
    }

    fun offsetMinutesFromJst(timeZoneId: String, atEpochMillis: Long = System.currentTimeMillis()): Int {
        val localTz = TimeZone.getTimeZone(normalizeTimeZoneId(timeZoneId))
        val localOffsetMs = localTz.getOffset(atEpochMillis)
        val jstOffsetMs = jstTimeZone.getOffset(atEpochMillis)
        return (localOffsetMs - jstOffsetMs) / 60_000
    }

    fun referenceEpochForDate(dateIso: String?): Long {
        if (dateIso.isNullOrBlank() || !TravelDateUtils.isValidDate(dateIso)) {
            return System.currentTimeMillis()
        }
        val utcMidnight = TravelDateUtils.isoToUtcMillis(dateIso) ?: return System.currentTimeMillis()
        return utcMidnight + 12L * 60L * 60L * 1000L
    }

    fun hasTimeDifferenceFromJst(timeZoneId: String, referenceDateIso: String? = null): Boolean {
        val refMillis = referenceEpochForDate(referenceDateIso)
        return offsetMinutesFromJst(timeZoneId, refMillis) != 0
    }

    fun formatDiffFromJstJa(timeZoneId: String, referenceDateIso: String? = null): String {
        val refMillis = referenceEpochForDate(referenceDateIso)
        val diffMins = offsetMinutesFromJst(timeZoneId, refMillis)
        if (diffMins == 0) return "日本と時差なし"
        val sign = if (diffMins > 0) "+" else "-"
        val absMins = abs(diffMins)
        val hours = absMins / 60
        val mins = absMins % 60
        return if (mins == 0) {
            "日本より${sign}${hours}時間"
        } else {
            "日本より${sign}${hours}時間${mins}分"
        }
    }

    fun formatCompactOffsetFromJst(timeZoneId: String, referenceDateIso: String? = null): String {
        val refMillis = referenceEpochForDate(referenceDateIso)
        val diffMins = offsetMinutesFromJst(timeZoneId, refMillis)
        if (diffMins == 0) return "時差なし"
        val sign = if (diffMins > 0) "+" else "-"
        val absMins = abs(diffMins)
        val hours = absMins / 60
        val mins = absMins % 60
        return if (mins == 0) "${sign}${hours}h" else "${sign}${hours}h${mins}m"
    }

    fun formatDayDeltaBadge(dayDelta: Int): String = when {
        dayDelta > 0 -> "+${dayDelta}日"
        dayDelta < 0 -> "${dayDelta}日"
        else -> ""
    }

    fun currentDualClockSnapshot(
        timeZoneId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DualClockSnapshot {
        val normalized = normalizeTimeZoneId(timeZoneId)
        val localTz = TimeZone.getTimeZone(normalized)

        val localCal = Calendar.getInstance(localTz).apply { timeInMillis = nowMillis }
        val jstCal = Calendar.getInstance(jstTimeZone).apply { timeInMillis = nowMillis }

        val localIso = formatCalIso(localCal)
        val jstIso = formatCalIso(jstCal)
        val localHm = formatCalHm(localCal)
        val jstHm = formatCalHm(jstCal)

        val dayDelta = TravelDateUtils.daysBetween(localIso, jstIso)
        val diffMins = offsetMinutesFromJst(normalized, nowMillis)

        return DualClockSnapshot(
            localCityLabel = shortCityLabel(normalized),
            localTime = localHm,
            localShortDate = TravelDateUtils.formatShortMonthDay(localIso),
            jstTime = jstHm,
            jstShortDate = TravelDateUtils.formatShortMonthDay(jstIso),
            jstDayDeltaFromLocal = dayDelta,
            diffLabelJa = formatDiffFromJstJa(normalized, null),
            hasTimeDiff = diffMins != 0
        )
    }

    fun convertDateTime(
        dateIso: String,
        timeHm: String,
        fromTzId: String,
        toTzId: String
    ): ConvertedDateTime {
        val fromTz = TimeZone.getTimeZone(normalizeTimeZoneId(fromTzId))
        val toTz = TimeZone.getTimeZone(normalizeTimeZoneId(toTzId))

        val dateParts = dateIso.split("-")
        val year = dateParts.getOrNull(0)?.toIntOrNull() ?: 2027
        val month = (dateParts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = dateParts.getOrNull(2)?.toIntOrNull() ?: 1
        val (hour, minute) = TravelDateUtils.parseHourMinute(timeHm)

        val sourceCal = Calendar.getInstance(fromTz).apply {
            clear()
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val epoch = sourceCal.timeInMillis

        val targetCal = Calendar.getInstance(toTz).apply {
            timeInMillis = epoch
        }
        val targetDateIso = formatCalIso(targetCal)
        val targetTimeHm = formatCalHm(targetCal)
        val delta = TravelDateUtils.daysBetween(dateIso, targetDateIso)

        return ConvertedDateTime(
            dateIso = targetDateIso,
            timeHm = targetTimeHm,
            dayDelta = delta,
            epochMillis = epoch
        )
    }

    fun resolveScheduleTimes(
        event: ScheduleEvent,
        tripTimeZoneId: String
    ): ResolvedScheduleTimes {
        val localTzId = normalizeTimeZoneId(tripTimeZoneId)
        val sourceMode = event.resolvedTimeZoneMode
        val sourceTzId = if (sourceMode == ScheduleTimeZoneMode.JST) JST_ID else localTzId
        val cleanEnd = event.endTime.trim().takeIf { it.isNotEmpty() && TravelDateUtils.isValidTime(it) }

        val localStart = convertDateTime(event.date, event.startTime, sourceTzId, localTzId)
        val jstStart = convertDateTime(event.date, event.startTime, sourceTzId, JST_ID)

        val localEnd = cleanEnd?.let { convertDateTime(event.date, it, sourceTzId, localTzId) }
        val jstEnd = cleanEnd?.let { convertDateTime(event.date, it, sourceTzId, JST_ID) }

        val localEndDayDelta = localEnd?.let { TravelDateUtils.daysBetween(localStart.dateIso, it.dateIso) } ?: 0
        val jstEndDayDelta = jstEnd?.let { TravelDateUtils.daysBetween(jstStart.dateIso, it.dateIso) } ?: 0
        val jstDayDeltaFromLocal = TravelDateUtils.daysBetween(localStart.dateIso, jstStart.dateIso)

        return ResolvedScheduleTimes(
            event = event,
            localDateIso = localStart.dateIso,
            localStartTime = localStart.timeHm,
            localEndTime = localEnd?.timeHm,
            localEndDayDelta = localEndDayDelta,
            jstDateIso = jstStart.dateIso,
            jstStartTime = jstStart.timeHm,
            jstEndTime = jstEnd?.timeHm,
            jstEndDayDelta = jstEndDayDelta,
            jstDayDeltaFromLocal = jstDayDeltaFromLocal,
            startEpochMillis = localStart.epochMillis
        )
    }

    private fun formatCalIso(cal: Calendar): String =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

    private fun formatCalHm(cal: Calendar): String =
        String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
}
