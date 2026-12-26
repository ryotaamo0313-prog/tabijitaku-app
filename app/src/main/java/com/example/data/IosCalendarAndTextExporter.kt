package com.example.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class IcsExportResult(
    val icsContent: String,
    val eventCount: Int,
    val hotelCount: Int
) {
    val totalCount: Int get() = eventCount + hotelCount
}

/**
 * Generates RFC 5545 compliant .ics (iCalendar) files for Apple Calendar on iPhone
 * and LINE-friendly formatted Japanese text summaries.
 */
object IosCalendarAndTextExporter {

    private const val CRLF = "\r\n"

    fun countItemsForScope(snapshot: TripExportSnapshot, scope: IcsExportScope): Pair<Int, Int> {
        val hotels = snapshot.bookings.filter {
            it.resolvedType == BookingType.HOTEL && TravelDateUtils.isValidDate(it.date)
        }
        val events = snapshot.scheduleEvents.filter { TravelDateUtils.isValidDate(it.date) }
        val targetDate = snapshot.selectedDate?.takeIf { TravelDateUtils.isValidDate(it) } ?: snapshot.trip.startDate

        return when (scope) {
            IcsExportScope.ALL -> events.size to hotels.size
            IcsExportScope.HOTELS_ONLY -> 0 to hotels.size
            IcsExportScope.SELECTED_DAY -> {
                val tripTz = snapshot.trip.resolvedTimeZoneId
                val dayEvents = events.count {
                    TravelTimeZoneUtils.resolveScheduleTimes(it, tripTz).localDateIso == targetDate
                }
                val dayHotels = hotels.count { hotel ->
                    if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                        targetDate >= hotel.date && targetDate < hotel.endDate
                    } else {
                        hotel.date == targetDate
                    }
                }
                dayEvents to dayHotels
            }
        }
    }

    fun generateIcs(
        snapshot: TripExportSnapshot,
        scope: IcsExportScope,
        nowMillis: Long = System.currentTimeMillis()
    ): IcsExportResult {
        val trip = snapshot.trip
        val tripTz = trip.resolvedTimeZoneId
        val targetDate = snapshot.selectedDate?.takeIf { TravelDateUtils.isValidDate(it) } ?: trip.startDate
        val dtStampUtc = formatUtcTimestamp(nowMillis)

        val resolvedEvents = snapshot.scheduleEvents
            .filter { TravelDateUtils.isValidDate(it.date) }
            .map { TravelTimeZoneUtils.resolveScheduleTimes(it, tripTz) }
            .sortedBy { it.startEpochMillis }
            .let { list ->
                when (scope) {
                    IcsExportScope.ALL -> list
                    IcsExportScope.HOTELS_ONLY -> emptyList()
                    IcsExportScope.SELECTED_DAY -> list.filter { it.localDateIso == targetDate }
                }
            }

        val hotelBookings = snapshot.bookings
            .filter { it.resolvedType == BookingType.HOTEL && TravelDateUtils.isValidDate(it.date) }
            .sortedBy { it.date }
            .let { list ->
                when (scope) {
                    IcsExportScope.ALL, IcsExportScope.HOTELS_ONLY -> list
                    IcsExportScope.SELECTED_DAY -> list.filter { hotel ->
                        if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                            targetDate >= hotel.date && targetDate < hotel.endDate
                        } else {
                            hotel.date == targetDate
                        }
                    }
                }
            }

        val sb = StringBuilder()
        appendLineFolded(sb, "BEGIN:VCALENDAR")
        appendLineFolded(sb, "VERSION:2.0")
        appendLineFolded(sb, "PRODID:-//Tabijitaku//iPhone Calendar Export//JA")
        appendLineFolded(sb, "CALSCALE:GREGORIAN")
        appendLineFolded(sb, "METHOD:PUBLISH")
        appendLineFolded(sb, "X-WR-CALNAME:${escapeIcsText("旅じたく - ${trip.title}")}")
        appendLineFolded(sb, "X-WR-TIMEZONE:$tripTz")

        // 1. Schedule events (exact UTC timestamps so iPhone displays accurately in any timezone)
        resolvedEvents.forEachIndexed { idx, resolved ->
            val ev = resolved.event
            val startEpoch = resolved.startEpochMillis
            val endEpoch = computeEventEndEpoch(ev, tripTz, startEpoch)
            val uid = "tabijitaku-ev-${ev.id.ifBlank { idx.toString() }}@tabijitaku.app"

            val summary = "[${ev.resolvedCategory.labelJa}] ${ev.title}"
            val descParts = buildList {
                add("旅行：${trip.title}（${trip.destination}）")
                add("現地時間：${resolved.localDateIso} ${resolved.localStartTime}" +
                    (resolved.localEndTime?.let { "〜$it" } ?: ""))
                if (TravelTimeZoneUtils.hasTimeDifferenceFromJst(tripTz, resolved.localDateIso)) {
                    add("日本時間：${resolved.jstDateIso} ${resolved.jstStartTime}" +
                        (resolved.jstEndTime?.let { "〜$it" } ?: ""))
                }
                if (ev.memo.isNotBlank()) add("メモ：${ev.memo}")
            }

            appendLineFolded(sb, "BEGIN:VEVENT")
            appendLineFolded(sb, "UID:$uid")
            appendLineFolded(sb, "DTSTAMP:$dtStampUtc")
            appendLineFolded(sb, "DTSTART:${formatUtcTimestamp(startEpoch)}")
            appendLineFolded(sb, "DTEND:${formatUtcTimestamp(endEpoch)}")
            appendLineFolded(sb, "SUMMARY:${escapeIcsText(summary)}")
            if (ev.location.isNotBlank()) {
                appendLineFolded(sb, "LOCATION:${escapeIcsText(ev.location)}")
            }
            appendLineFolded(sb, "DESCRIPTION:${escapeIcsText(descParts.joinToString("\n"))}")
            appendLineFolded(sb, "END:VEVENT")
        }

        // 2. Hotel stays (all-day multi-night spans per RFC 5545 exclusive DTEND)
        hotelBookings.forEachIndexed { idx, hotel ->
            val checkInIso = hotel.date
            val checkOutIso = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                hotel.endDate
            } else {
                TravelDateUtils.addDays(checkInIso, 1)
            }
            val nights = TravelDateUtils.daysBetween(checkInIso, checkOutIso).coerceAtLeast(1)
            val uid = "tabijitaku-hotel-${hotel.id.ifBlank { idx.toString() }}@tabijitaku.app"

            val descParts = buildList {
                add("宿泊期間：${TravelDateUtils.formatShortMonthDay(checkInIso)} 〜 ${TravelDateUtils.formatShortMonthDay(checkOutIso)}（${nights}泊）")
                if (hotel.time.isNotBlank()) add("チェックイン時刻：${hotel.time}")
                if (hotel.seatOrRoom.isNotBlank()) add("部屋・プラン：${hotel.seatOrRoom}")
                if (hotel.confirmationCode.isNotBlank()) add("予約番号：${hotel.confirmationCode}")
                if (hotel.provider.isNotBlank()) add("予約サイト/会社：${hotel.provider}")
                if (hotel.memo.isNotBlank()) add("メモ：${hotel.memo}")
            }

            appendLineFolded(sb, "BEGIN:VEVENT")
            appendLineFolded(sb, "UID:$uid")
            appendLineFolded(sb, "DTSTAMP:$dtStampUtc")
            appendLineFolded(sb, "DTSTART;VALUE=DATE:${checkInIso.replace("-", "")}")
            appendLineFolded(sb, "DTEND;VALUE=DATE:${checkOutIso.replace("-", "")}")
            appendLineFolded(sb, "SUMMARY:${escapeIcsText("[宿泊] ${hotel.title}")}")
            if (hotel.location.isNotBlank()) {
                appendLineFolded(sb, "LOCATION:${escapeIcsText(hotel.location)}")
            }
            appendLineFolded(sb, "DESCRIPTION:${escapeIcsText(descParts.joinToString("\n"))}")
            appendLineFolded(sb, "END:VEVENT")
        }

        appendLineFolded(sb, "END:VCALENDAR")

        return IcsExportResult(
            icsContent = sb.toString(),
            eventCount = resolvedEvents.size,
            hotelCount = hotelBookings.size
        )
    }

    fun generateLineText(
        snapshot: TripExportSnapshot,
        section: TextShareSection
    ): String {
        val trip = snapshot.trip
        val tripTz = trip.resolvedTimeZoneId
        val sb = StringBuilder()

        sb.appendLine("✈️ ${trip.title}（${trip.destination}）")
        sb.appendLine("📅 ${TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate)}")
        sb.appendLine()

        if (section == TextShareSection.ALL || section == TextShareSection.ITINERARY_HOTELS) {
            val hotels = snapshot.bookings
                .filter { it.resolvedType == BookingType.HOTEL }
                .sortedBy { it.date }
            if (hotels.isNotEmpty()) {
                sb.appendLine("🏨 宿泊ホテル")
                hotels.forEach { hotel ->
                    val span = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                        "${TravelDateUtils.formatShortMonthDay(hotel.date)}〜${TravelDateUtils.formatShortMonthDay(hotel.endDate)}"
                    } else {
                        TravelDateUtils.formatShortMonthDay(hotel.date)
                    }
                    sb.append("・$span ${hotel.title}")
                    if (hotel.confirmationCode.isNotBlank()) sb.append("（予約番号: ${hotel.confirmationCode}）")
                    sb.appendLine()
                    if (hotel.location.isNotBlank()) sb.appendLine("  場所: ${hotel.location}")
                }
                sb.appendLine()
            }

            val resolved = snapshot.scheduleEvents
                .filter { TravelDateUtils.isValidDate(it.date) }
                .map { TravelTimeZoneUtils.resolveScheduleTimes(it, tripTz) }
                .sortedBy { it.startEpochMillis }
            if (resolved.isNotEmpty()) {
                sb.appendLine("🗓 旅程タイムライン")
                val grouped = resolved.groupBy { it.localDateIso }
                grouped.keys.sorted().forEach { dateIso ->
                    val dayNum = TravelDateUtils.daysBetween(trip.startDate, dateIso) + 1
                    val dayPrefix = if (dayNum >= 1) "DAY $dayNum " else ""
                    sb.appendLine("【${dayPrefix}${TravelDateUtils.formatShortMonthDay(dateIso)}】")
                    grouped[dateIso].orEmpty().forEach { item ->
                        val timeRange = item.localEndTime?.let { "${item.localStartTime}〜$it" } ?: item.localStartTime
                        sb.append("  $timeRange [${item.event.resolvedCategory.labelJa}] ${item.event.title}")
                        if (item.event.location.isNotBlank()) sb.append(" @${item.event.location}")
                        sb.appendLine()
                    }
                }
                sb.appendLine()
            }
        }

        if (section == TextShareSection.ALL || section == TextShareSection.PACKING) {
            if (snapshot.packingItems.isNotEmpty()) {
                val preparedCount = snapshot.packingItems.count { it.prepared }
                val packedCount = snapshot.packingItems.count { it.packed }
                sb.appendLine("🧳 持ち物リスト（準備 $preparedCount/${snapshot.packingItems.size} ・ 荷入れ $packedCount/${snapshot.packingItems.size}）")
                PackingCategory.entries.forEach { cat ->
                    val items = snapshot.packingItems.filter { it.resolvedCategory == cat }
                    if (items.isNotEmpty()) {
                        sb.appendLine("■ ${cat.labelJa}")
                        items.forEach { item ->
                            val prepMark = if (item.prepared) "☑" else "☐"
                            val packMark = if (item.packed) "☑" else "☐"
                            val qty = if (item.quantityInt > 1) " ×${item.quantityInt}" else ""
                            val star = if (item.essential) " ★必須" else ""
                            val who = if (item.assigneeName.isNotBlank()) " [${item.assigneeName}]" else ""
                            sb.appendLine("  [準$prepMark 入$packMark] ${item.name}$qty$star$who")
                        }
                    }
                }
                sb.appendLine()
            }

            if (snapshot.prepTasks.isNotEmpty()) {
                val doneCount = snapshot.prepTasks.count { it.completed }
                sb.appendLine("📝 出発前の準備タスク（$doneCount/${snapshot.prepTasks.size} 完了）")
                snapshot.prepTasks.forEach { task ->
                    val mark = if (task.completed) "☑" else "☐"
                    sb.appendLine("  $mark [${task.resolvedTiming.shortLabelJa}] ${task.title}")
                }
                sb.appendLine()
            }
        }

        if (section == TextShareSection.ALL || section == TextShareSection.PARKS) {
            val planBySpotId = snapshot.parkPlans.associateBy { it.spotId }
            val activeSpots = CaliforniaParksCatalog.spots.mapNotNull { spot ->
                val status = planBySpotId[spot.id]?.resolvedStatus ?: ParkPlanStatus.NONE
                if (status != ParkPlanStatus.NONE) spot to status else null
            }
            if (activeSpots.isNotEmpty()) {
                sb.appendLine("🎢 カリフォルニア3パーク攻略リスト")
                CaliforniaParkId.entries.forEach { park ->
                    val parkSpots = activeSpots.filter { it.first.parkId == park }
                    if (parkSpots.isNotEmpty()) {
                        sb.appendLine("■ ${park.shortLabelJa}")
                        parkSpots.forEach { (spot, status) ->
                            sb.appendLine("  ・[${status.labelJa}] ${spot.titleJa}（${spot.passTag}）")
                        }
                    }
                }
                sb.appendLine()
            }
        }

        if (trip.notes.isNotBlank() && section == TextShareSection.ALL) {
            sb.appendLine("📌 旅行メモ")
            sb.appendLine(trip.notes.trim())
        }

        return sb.toString().trim()
    }

    private fun computeEventEndEpoch(
        event: ScheduleEvent,
        tripTimeZoneId: String,
        startEpoch: Long
    ): Long {
        val cleanEnd = event.endTime.trim()
        if (cleanEnd.isNotEmpty() && TravelDateUtils.isValidTime(cleanEnd)) {
            val sourceTz = if (event.resolvedTimeZoneMode == ScheduleTimeZoneMode.JST) {
                TravelTimeZoneUtils.JST_ID
            } else {
                TravelTimeZoneUtils.normalizeTimeZoneId(tripTimeZoneId)
            }
            val endConverted = TravelTimeZoneUtils.convertDateTime(event.date, cleanEnd, sourceTz, sourceTz)
            return if (endConverted.epochMillis > startEpoch) {
                endConverted.epochMillis
            } else {
                // Handle overnight schedule items (e.g. 22:00 - 01:00)
                endConverted.epochMillis + 24L * 60L * 60L * 1000L
            }
        }
        return startEpoch + 60L * 60L * 1000L // Default 1 hour duration
    }

    private fun formatUtcTimestamp(epochMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochMillis
        }
        return String.format(
            Locale.US,
            "%04d%02d%02dT%02d%02d%02dZ",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
    }

    private fun escapeIcsText(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace("\r", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")

    /**
     * Folds a single iCalendar content line to <= 75 UTF-8 octets per RFC 5545 Section 3.1.
     */
    private fun appendLineFolded(sb: StringBuilder, line: String) {
        val bytes = line.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 75) {
            sb.append(line).append(CRLF)
            return
        }
        var currentLineBytes = 0
        for (ch in line) {
            val charStr = ch.toString()
            val charBytes = charStr.toByteArray(Charsets.UTF_8).size
            if (currentLineBytes + charBytes > 74) {
                sb.append(CRLF).append(' ')
                currentLineBytes = 1
            }
            sb.append(ch)
            currentLineBytes += charBytes
        }
        sb.append(CRLF)
    }
}
