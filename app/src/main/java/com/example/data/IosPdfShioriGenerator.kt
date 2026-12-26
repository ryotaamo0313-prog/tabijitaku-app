package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Native Android [PdfDocument] multi-page A4 travel booklet ("しおり") generator.
 * Zero external libraries — renders vector Japanese typography that opens natively inside
 * LINE on both iPhone and Android with pinch-zoom and crisp print quality.
 */
object IosPdfShioriGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val MARGIN_TOP = 38f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2

    fun generatePdfBytes(snapshot: TripExportSnapshot): ByteArray {
        val document = PdfDocument()
        try {
            val renderer = PdfBookletRenderer(document, snapshot)
            renderer.renderAll()
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            return out.toByteArray()
        } finally {
            document.close()
        }
    }

    private class PdfBookletRenderer(
        private val document: PdfDocument,
        private val snapshot: TripExportSnapshot
    ) {
        private val trip = snapshot.trip
        private val tripTz = trip.resolvedTimeZoneId
        private val accentColor = themeIntColor(trip.resolvedTheme)
        private val softAccentColor = themeSoftIntColor(trip.resolvedTheme)

        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY = MARGIN_TOP

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FAF9F6")
            style = Paint.Style.FILL
        }
        private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0DDD4")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        private val accentFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        private val softFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softAccentColor
            style = Paint.Style.FILL
        }
        private val hotelBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFF6E6")
            style = Paint.Style.FILL
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 1.6f
        }
        private val lightRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#ECE9E2")
            strokeWidth = 0.7f
        }

        private val heroKickerPaint = textPaint(9f, Color.argb(220, 255, 255, 255), bold = true)
        private val heroTitlePaint = textPaint(20f, Color.WHITE, bold = true)
        private val heroMetaPaint = textPaint(11f, Color.argb(240, 255, 255, 255), bold = false)
        private val sectionTitlePaint = textPaint(13.5f, Color.parseColor("#1C1B1F"), bold = true)
        private val subTitlePaint = textPaint(11f, accentColor, bold = true)
        private val itemTitlePaint = textPaint(11f, Color.parseColor("#1C1B1F"), bold = true)
        private val bodyPaint = textPaint(9.8f, Color.parseColor("#38363D"), bold = false)
        private val mutedPaint = textPaint(9f, Color.parseColor("#6D6A73"), bold = false)
        private val badgeTextPaint = textPaint(8.5f, accentColor, bold = true)
        private val whiteBadgeTextPaint = textPaint(8.5f, Color.WHITE, bold = true)
        private val hotelTextPaint = textPaint(9.5f, Color.parseColor("#8A5300"), bold = true)
        private val footerPaint = textPaint(8.5f, Color.parseColor("#88858E"), bold = false)

        fun renderAll() {
            startNewPage()
            drawHeroBanner()

            val hotels = snapshot.bookings
                .filter { it.resolvedType == BookingType.HOTEL }
                .sortedBy { it.date }
            val otherBookings = snapshot.bookings
                .filter { it.resolvedType != BookingType.HOTEL }
                .sortedWith(compareBy({ it.date }, { it.time }))
            val resolvedEvents = snapshot.scheduleEvents
                .filter { TravelDateUtils.isValidDate(it.date) }
                .map { TravelTimeZoneUtils.resolveScheduleTimes(it, tripTz) }
                .sortedBy { it.startEpochMillis }

            // 1. Hotels
            drawSectionHeader("宿泊ホテル（${hotels.size}件）")
            if (hotels.isEmpty()) {
                drawMutedNote("宿泊ホテルはまだ登録されていません。")
            } else {
                hotels.forEach { hotel ->
                    val checkOut = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                        hotel.endDate
                    } else {
                        TravelDateUtils.addDays(hotel.date, 1)
                    }
                    val nights = TravelDateUtils.daysBetween(hotel.date, checkOut).coerceAtLeast(1)
                    val span = "${TravelDateUtils.formatShortMonthDay(hotel.date)} 〜 ${TravelDateUtils.formatShortMonthDay(checkOut)}（${nights}泊）"
                    val details = buildList {
                        if (hotel.time.isNotBlank()) add("チェックイン：${hotel.time}")
                        if (hotel.confirmationCode.isNotBlank()) add("予約番号：${hotel.confirmationCode}")
                        if (hotel.seatOrRoom.isNotBlank()) add("部屋・プラン：${hotel.seatOrRoom}")
                        if (hotel.provider.isNotBlank()) add("予約先：${hotel.provider}")
                        if (hotel.location.isNotBlank()) add("場所：${hotel.location}")
                        if (hotel.memo.isNotBlank()) add("メモ：${hotel.memo}")
                    }
                    drawInfoCard(
                        badge = span,
                        title = hotel.title,
                        detailLines = details
                    )
                }
            }

            // 2. Daily Itinerary
            drawSectionHeader("日別旅程タイムライン（${resolvedEvents.size}件）")
            if (resolvedEvents.isEmpty()) {
                drawMutedNote("旅程の予定はまだ登録されていません。")
            } else {
                val byDate = resolvedEvents.groupBy { it.localDateIso }
                byDate.keys.sorted().forEach { dateIso ->
                    val dayNum = if (TravelDateUtils.isValidDate(trip.startDate)) {
                        TravelDateUtils.daysBetween(trip.startDate, dateIso) + 1
                    } else 0
                    val heading = buildString {
                        if (dayNum >= 1) append("DAY $dayNum ・ ")
                        append(TravelDateUtils.formatFullJapaneseDate(dateIso))
                    }
                    drawDayHeaderBand(heading)

                    val dayHotels = hotels.filter { h ->
                        if (h.endDate.isNotBlank() && h.endDate > h.date) {
                            dateIso >= h.date && dateIso < h.endDate
                        } else {
                            h.date == dateIso
                        }
                    }
                    dayHotels.forEach { h ->
                        ensureSpace(22f)
                        val c = canvas!!
                        val rect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + 18f)
                        c.drawRoundRect(rect, 4f, 4f, hotelBandPaint)
                        c.drawText("宿泊：${h.title}", MARGIN_X + 8f, cursorY + 12.5f, hotelTextPaint)
                        cursorY += 22f
                    }

                    byDate[dateIso].orEmpty().forEach { item ->
                        val ev = item.event
                        val timeRange = item.localEndTime?.let { "${item.localStartTime}〜$it" } ?: item.localStartTime
                        val jstPart = if (TravelTimeZoneUtils.hasTimeDifferenceFromJst(tripTz, item.localDateIso)) {
                            "（日本 ${item.jstStartTime}）"
                        } else ""
                        val details = buildList {
                            if (ev.location.isNotBlank()) add("場所：${ev.location}")
                            if (ev.memo.isNotBlank()) add("メモ：${ev.memo}")
                        }
                        drawTimelineRow(
                            timeLabel = timeRange,
                            categoryLabel = "${ev.resolvedCategory.labelJa}$jstPart",
                            title = ev.title,
                            detailLines = details
                        )
                    }
                    cursorY += 6f
                }
            }

            // 3. Packing List
            val preparedCount = snapshot.packingItems.count { it.prepared }
            val packedCount = snapshot.packingItems.count { it.packed }
            drawSectionHeader("持ち物リスト（準備 ${preparedCount}/${snapshot.packingItems.size} ・ 荷入れ ${packedCount}/${snapshot.packingItems.size}）")
            if (snapshot.packingItems.isEmpty()) {
                drawMutedNote("持ち物はまだ登録されていません。")
            } else {
                PackingCategory.entries.forEach { cat ->
                    val items = snapshot.packingItems.filter { it.resolvedCategory == cat }
                    if (items.isNotEmpty()) {
                        val catPrepared = items.count { it.prepared }
                        val catPacked = items.count { it.packed }
                        drawSubHeading("${cat.labelJa}（準備 $catPrepared/${items.size} ・ 荷入れ $catPacked/${items.size}）")
                        items.forEach { item ->
                            val prepMark = if (item.prepared) "☑" else "☐"
                            val packMark = if (item.packed) "☑" else "☐"
                            val qty = if (item.quantityInt > 1) " ×${item.quantityInt}" else ""
                            val essential = if (item.essential) " [必須]" else ""
                            val who = if (item.assigneeName.isNotBlank()) "（${item.assigneeName}）" else ""
                            val note = if (item.note.isNotBlank()) " — ${item.note}" else ""
                            drawWrappedLine("[準$prepMark / 入$packMark] ${item.name}$qty$essential$who$note", bodyPaint, indent = 8f)
                        }
                        cursorY += 6f
                    }
                }
            }

            // 4. Bookings & Prep Tasks
            if (otherBookings.isNotEmpty() || snapshot.prepTasks.isNotEmpty()) {
                drawSectionHeader("予約・出発前の準備")
                otherBookings.forEach { b ->
                    val dt = buildString {
                        append(b.resolvedType.labelJa)
                        if (b.date.isNotBlank()) {
                            append(" ・ ")
                            append(TravelDateUtils.formatShortMonthDay(b.date))
                            if (b.time.isNotBlank()) append(" ${b.time}")
                        }
                    }
                    val details = buildList {
                        if (b.confirmationCode.isNotBlank()) add("予約番号：${b.confirmationCode}")
                        if (b.seatOrRoom.isNotBlank()) add("座席・詳細：${b.seatOrRoom}")
                        if (b.location.isNotBlank()) add("場所：${b.location}")
                        if (b.memo.isNotBlank()) add("メモ：${b.memo}")
                    }
                    drawInfoCard(badge = dt, title = b.title, detailLines = details)
                }

                if (snapshot.prepTasks.isNotEmpty()) {
                    val donePrep = snapshot.prepTasks.count { it.completed }
                    drawSubHeading("出発前の準備タスク（$donePrep/${snapshot.prepTasks.size} 完了）")
                    snapshot.prepTasks.forEach { task ->
                        val mark = if (task.completed) "☑" else "☐"
                        val who = if (task.assigneeName.isNotBlank()) "（${task.assigneeName}）" else ""
                        drawWrappedLine("$mark [${task.resolvedTiming.shortLabelJa}] ${task.title}$who", bodyPaint, indent = 8f)
                    }
                    cursorY += 6f
                }
            }

            // 5. California 3 Parks Plan
            val planBySpotId = snapshot.parkPlans.associateBy { it.spotId }
            val activeParkSpots = CaliforniaParksCatalog.spots.mapNotNull { spot ->
                val plan = planBySpotId[spot.id]
                val status = plan?.resolvedStatus ?: ParkPlanStatus.NONE
                if (status != ParkPlanStatus.NONE) Triple(spot, status, plan?.memo.orEmpty()) else null
            }
            if (activeParkSpots.isNotEmpty()) {
                drawSectionHeader("カリフォルニア3パーク攻略リスト（${activeParkSpots.size}件）")
                CaliforniaParkId.entries.forEach { park ->
                    val parkSpots = activeParkSpots.filter { it.first.parkId == park }
                    if (parkSpots.isNotEmpty()) {
                        drawSubHeading("${park.fullNameJa}（${parkSpots.size}件）")
                        parkSpots.forEach { (spot, status, memo) ->
                            val details = buildList {
                                add(spot.tipJa)
                                if (memo.isNotBlank()) add("メモ：$memo")
                            }
                            drawInfoCard(
                                badge = "${status.labelJa} ・ ${spot.passTag} ・ ${spot.landJa}",
                                title = spot.titleJa,
                                detailLines = details
                            )
                        }
                    }
                }
            }

            // 6. Journal & Trip Notes
            val sortedJournals = snapshot.journalEntries.sortedByDescending { it.date }
            if (sortedJournals.isNotEmpty() || trip.notes.isNotBlank()) {
                drawSectionHeader("旅ログ・旅行メモ")
                if (trip.notes.isNotBlank()) {
                    drawInfoCard(
                        badge = "旅行メモ",
                        title = trip.title.ifBlank { "メモ" },
                        detailLines = trip.notes.trim().lines().filter { it.isNotBlank() }
                    )
                }
                sortedJournals.forEach { entry ->
                    val stars = "★".repeat(entry.ratingInt) + "☆".repeat(5 - entry.ratingInt)
                    val datePart = if (entry.date.isNotBlank()) "${TravelDateUtils.formatShortMonthDay(entry.date)} ・ " else ""
                    val details = buildList {
                        if (entry.location.isNotBlank()) add("場所：${entry.location}")
                        if (entry.content.isNotBlank()) addAll(entry.content.trim().lines())
                        if (entry.authorName.isNotBlank()) add("記録：${entry.authorName}")
                    }
                    drawInfoCard(
                        badge = "$datePart${entry.resolvedMood.labelJa}  $stars",
                        title = entry.title,
                        detailLines = details
                    )
                }
            }

            finishCurrentPage()
        }

        private fun drawHeroBanner() {
            val titleLines = wrapText(trip.title.ifBlank { "旅行プラン" }, heroTitlePaint, CONTENT_WIDTH - 28f)
            val metaLine = buildList {
                if (trip.destination.isNotBlank()) add(trip.destination)
                if (trip.startDate.isNotBlank()) add(TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate))
            }.joinToString("  ／  ")
            val hotelsCount = snapshot.bookings.count { it.resolvedType == BookingType.HOTEL }
            val preparedCount = snapshot.packingItems.count { it.prepared }
            val packedCount = snapshot.packingItems.count { it.packed }
            val parksCount = snapshot.parkPlans.count { it.resolvedStatus != ParkPlanStatus.NONE }
            val summaryLine = buildString {
                append("予定 ${snapshot.scheduleEvents.size}件 ・ 宿泊 ${hotelsCount}件 ・ 準備 $preparedCount/${snapshot.packingItems.size} / 荷入れ $packedCount/${snapshot.packingItems.size}")
                if (parksCount > 0) append(" ・ 3パーク ${parksCount}件")
            }

            val boxHeight = 30f + titleLines.size * 24f + (if (metaLine.isNotBlank()) 18f else 0f) + 22f
            val rect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxHeight)
            val c = canvas!!
            c.drawRoundRect(rect, 12f, 12f, accentFillPaint)

            var y = cursorY + 20f
            c.drawText("TABIJITAKU TRAVEL BOOKLET", MARGIN_X + 14f, y, heroKickerPaint)
            y += 22f
            titleLines.forEach { line ->
                c.drawText(line, MARGIN_X + 14f, y, heroTitlePaint)
                y += 24f
            }
            if (metaLine.isNotBlank()) {
                c.drawText(metaLine, MARGIN_X + 14f, y, heroMetaPaint)
                y += 18f
            }
            c.drawText(summaryLine, MARGIN_X + 14f, y, heroMetaPaint)
            cursorY += boxHeight + 16f
        }

        private fun drawSectionHeader(title: String) {
            ensureSpace(44f)
            cursorY += 4f
            val c = canvas!!
            c.drawText(title, MARGIN_X, cursorY + 13f, sectionTitlePaint)
            cursorY += 18f
            c.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
            cursorY += 10f
        }

        private fun drawSubHeading(title: String) {
            ensureSpace(26f)
            val c = canvas!!
            c.drawText(title, MARGIN_X, cursorY + 11f, subTitlePaint)
            cursorY += 17f
        }

        private fun drawDayHeaderBand(title: String) {
            ensureSpace(32f)
            val c = canvas!!
            val rect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + 22f)
            c.drawRoundRect(rect, 6f, 6f, softFillPaint)
            c.drawText(title, MARGIN_X + 10f, cursorY + 14.5f, subTitlePaint)
            cursorY += 27f
        }

        private fun drawMutedNote(text: String) {
            ensureSpace(22f)
            canvas!!.drawText(text, MARGIN_X + 4f, cursorY + 11f, mutedPaint)
            cursorY += 20f
        }

        private fun drawInfoCard(badge: String, title: String, detailLines: List<String>) {
            val innerWidth = CONTENT_WIDTH - 20f
            val wrappedTitle = wrapText(title, itemTitlePaint, innerWidth)
            val wrappedDetails = detailLines.flatMap { wrapText(it, bodyPaint, innerWidth) }
            val height = 10f +
                (if (badge.isNotBlank()) 15f else 0f) +
                wrappedTitle.size * 15f +
                wrappedDetails.size * 13.5f +
                8f

            ensureSpace(height + 6f)
            val c = canvas!!
            val rect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + height)
            c.drawRoundRect(rect, 8f, 8f, cardFillPaint)
            c.drawRoundRect(rect, 8f, 8f, cardBorderPaint)

            var y = cursorY + 16f
            if (badge.isNotBlank()) {
                c.drawText(badge, MARGIN_X + 10f, y, badgeTextPaint)
                y += 15f
            }
            wrappedTitle.forEach { line ->
                c.drawText(line, MARGIN_X + 10f, y, itemTitlePaint)
                y += 15f
            }
            wrappedDetails.forEach { line ->
                c.drawText(line, MARGIN_X + 10f, y, bodyPaint)
                y += 13.5f
            }
            cursorY += height + 7f
        }

        private fun drawTimelineRow(
            timeLabel: String,
            categoryLabel: String,
            title: String,
            detailLines: List<String>
        ) {
            val innerWidth = CONTENT_WIDTH - 16f
            val wrappedTitle = wrapText(title, itemTitlePaint, innerWidth)
            val wrappedDetails = detailLines.flatMap { wrapText(it, bodyPaint, innerWidth) }
            val blockHeight = 20f + wrappedTitle.size * 15f + wrappedDetails.size * 13.5f + 8f

            ensureSpace(blockHeight + 4f)
            val c = canvas!!

            val pillWidth = (whiteBadgeTextPaint.measureText(timeLabel) + 12f).coerceAtLeast(46f)
            val pillRect = RectF(MARGIN_X + 4f, cursorY + 1f, MARGIN_X + 4f + pillWidth, cursorY + 15f)
            c.drawRoundRect(pillRect, 4f, 4f, accentFillPaint)
            c.drawText(timeLabel, MARGIN_X + 10f, cursorY + 11.2f, whiteBadgeTextPaint)
            c.drawText(categoryLabel, MARGIN_X + pillWidth + 12f, cursorY + 11.2f, mutedPaint)

            var y = cursorY + 28f
            wrappedTitle.forEach { line ->
                c.drawText(line, MARGIN_X + 6f, y, itemTitlePaint)
                y += 15f
            }
            wrappedDetails.forEach { line ->
                c.drawText(line, MARGIN_X + 6f, y, bodyPaint)
                y += 13.5f
            }
            c.drawLine(MARGIN_X + 4f, y - 4f, PAGE_WIDTH - MARGIN_X - 4f, y - 4f, lightRulePaint)
            cursorY = y + 2f
        }

        private fun drawWrappedLine(text: String, paint: Paint, indent: Float = 0f) {
            val lines = wrapText(text, paint, CONTENT_WIDTH - indent)
            lines.forEach { line ->
                ensureSpace(15f)
                canvas!!.drawText(line, MARGIN_X + indent, cursorY + 11f, paint)
                cursorY += 14f
            }
        }

        private fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                finishCurrentPage()
                startNewPage()
            }
        }

        private fun startNewPage() {
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(info)
            currentPage = page
            canvas = page.canvas.also { c ->
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)
            }
            cursorY = MARGIN_TOP
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = page.canvas
            val footerLeft = "旅じたく — ${trip.title.ifBlank { "旅行しおり" }}"
            val footerRight = "Page $pageNumber"
            c.drawText(footerLeft, MARGIN_X, PAGE_HEIGHT - 18f, footerPaint)
            val rightW = footerPaint.measureText(footerRight)
            c.drawText(footerRight, PAGE_WIDTH - MARGIN_X - rightW, PAGE_HEIGHT - 18f, footerPaint)
            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
            if (text.isEmpty()) return emptyList()
            val result = mutableListOf<String>()
            val paragraphs = text.replace("\r\n", "\n").split("\n")
            paragraphs.forEach { para ->
                if (para.isEmpty()) {
                    result.add("")
                } else {
                    var start = 0
                    while (start < para.length) {
                        val count = paint.breakText(para, start, para.length, true, maxWidth, null)
                        val step = count.coerceAtLeast(1)
                        result.add(para.substring(start, start + step))
                        start += step
                    }
                }
            }
            return result
        }

        private fun textPaint(sizeSp: Float, colorInt: Int, bold: Boolean): Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizeSp
                color = colorInt
                typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

        private fun themeIntColor(theme: TripThemeColor): Int = when (theme) {
            TripThemeColor.TEAL -> Color.parseColor("#0F7A7A")
            TripThemeColor.TERRACOTTA -> Color.parseColor("#C85A32")
            TripThemeColor.INDIGO -> Color.parseColor("#3B52A8")
            TripThemeColor.SAGE -> Color.parseColor("#3E7A56")
            TripThemeColor.AMBER -> Color.parseColor("#B56F12")
        }

        private fun themeSoftIntColor(theme: TripThemeColor): Int = when (theme) {
            TripThemeColor.TEAL -> Color.parseColor("#E5F3F3")
            TripThemeColor.TERRACOTTA -> Color.parseColor("#FCECE6")
            TripThemeColor.INDIGO -> Color.parseColor("#E9EDFA")
            TripThemeColor.SAGE -> Color.parseColor("#E8F4EC")
            TripThemeColor.AMBER -> Color.parseColor("#FBF1E1")
        }
    }
}
