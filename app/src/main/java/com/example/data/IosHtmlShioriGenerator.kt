package com.example.data

import java.net.URLEncoder

/**
 * Generates a 100% self-contained, zero-JavaScript, UTF-8 BOM HTML travel booklet ("しおり").
 *
 * Designed specifically to avoid the classic iPhone LINE / iOS Quick Look failure modes:
 * - ZERO <script> tags: all sections are always rendered and visible without JS execution.
 * - UTF-8 BOM prepended in [generateHtmlBytes] + <meta charset="UTF-8"> first in <head>
 *   to prevent Shift-JIS / Latin-1 mojibake in iOS LINE's built-in file viewer.
 * - Explicit light color-scheme & iOS Japanese font stack so dark mode never causes blank text.
 * - Pure anchor-link navigation (#hotels, #itinerary, #packing, #manage, #parks, #journal)
 *   and print-friendly CSS.
 */
object IosHtmlShioriGenerator {

    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun generateHtmlBytes(snapshot: TripExportSnapshot): ByteArray {
        val html = generateHtml(snapshot)
        return UTF8_BOM + html.toByteArray(Charsets.UTF_8)
    }

    fun generateHtml(snapshot: TripExportSnapshot): String {
        val trip = snapshot.trip
        val tripTz = trip.resolvedTimeZoneId
        val accentHex = themeHex(trip.resolvedTheme)
        val softBgHex = themeSoftHex(trip.resolvedTheme)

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
        val eventsByDate = resolvedEvents.groupBy { it.localDateIso }
        val preparedCount = snapshot.packingItems.count { it.prepared }
        val packedCount = snapshot.packingItems.count { it.packed }

        val planBySpotId = snapshot.parkPlans.associateBy { it.spotId }
        val activeParkSpots = CaliforniaParksCatalog.spots.mapNotNull { spot ->
            val plan = planBySpotId[spot.id]
            val status = plan?.resolvedStatus ?: ParkPlanStatus.NONE
            if (status != ParkPlanStatus.NONE) Triple(spot, status, plan?.memo.orEmpty()) else null
        }

        val sortedJournals = snapshot.journalEntries.sortedByDescending { it.date }

        val sb = StringBuilder(24 * 1024)
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"ja\">")
        sb.appendLine("<head>")
        sb.appendLine("<meta charset=\"UTF-8\">")
        sb.appendLine("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\">")
        sb.appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        sb.appendLine("<meta name=\"color-scheme\" content=\"light only\">")
        sb.appendLine("<title>${esc(trip.title.ifBlank { "旅じたく しおり" })} — 旅じたく</title>")
        sb.appendLine("<style>")
        sb.appendLine(buildCss(accentHex, softBgHex))
        sb.appendLine("</style>")
        sb.appendLine("</head>")
        sb.appendLine("<body>")
        sb.appendLine("<div class=\"page\">")

        // Hero Header
        sb.appendLine("<header class=\"hero\">")
        sb.appendLine("  <div class=\"hero-kicker\">TABIJITAKU TRAVEL BOOKLET</div>")
        sb.appendLine("  <h1 class=\"hero-title\">${esc(trip.title.ifBlank { "旅行プラン" })}</h1>")
        sb.appendLine("  <div class=\"hero-meta\">")
        if (trip.destination.isNotBlank()) {
            sb.appendLine("    <span class=\"hero-pill\">📍 ${esc(trip.destination)}</span>")
        }
        if (trip.startDate.isNotBlank()) {
            sb.appendLine("    <span class=\"hero-pill\">📅 ${esc(TravelDateUtils.formatTripPeriod(trip.startDate, trip.endDate))}</span>")
        }
        sb.appendLine("  </div>")
        sb.appendLine("  <div class=\"kpi-row\">")
        sb.appendLine("    <span class=\"kpi\">🗓 予定 ${resolvedEvents.size}件</span>")
        sb.appendLine("    <span class=\"kpi\">🏨 宿泊 ${hotels.size}件</span>")
        sb.appendLine("    <span class=\"kpi\">🧳 準備 ${preparedCount}/${snapshot.packingItems.size}・荷入れ ${packedCount}/${snapshot.packingItems.size}</span>")
        if (activeParkSpots.isNotEmpty()) {
            sb.appendLine("    <span class=\"kpi\">🎢 3パーク ${activeParkSpots.size}件</span>")
        }
        sb.appendLine("  </div>")
        sb.appendLine("</header>")

        // Quick-jump Table of Contents (Pure anchor links - ZERO JS)
        sb.appendLine("<nav class=\"toc\" aria-label=\"目次\">")
        sb.appendLine("  <a class=\"toc-link\" href=\"#hotels\">🏨 宿泊ホテル</a>")
        sb.appendLine("  <a class=\"toc-link\" href=\"#itinerary\">🗓 旅程</a>")
        sb.appendLine("  <a class=\"toc-link\" href=\"#packing\">🧳 持ち物</a>")
        sb.appendLine("  <a class=\"toc-link\" href=\"#manage\">📋 予約・準備</a>")
        if (activeParkSpots.isNotEmpty()) {
            sb.appendLine("  <a class=\"toc-link\" href=\"#parks\">🎢 3パーク</a>")
        }
        if (sortedJournals.isNotEmpty() || trip.notes.isNotBlank()) {
            sb.appendLine("  <a class=\"toc-link\" href=\"#journal\">📖 旅ログ・メモ</a>")
        }
        sb.appendLine("</nav>")

        // Section 1: Hotels
        sb.appendLine("<section id=\"hotels\" class=\"section\">")
        sb.appendLine("  <h2 class=\"sec-title\">🏨 宿泊ホテル（${hotels.size}件）</h2>")
        if (hotels.isEmpty()) {
            sb.appendLine("  <p class=\"empty\">宿泊ホテルはまだ登録されていません。</p>")
        } else {
            hotels.forEach { hotel ->
                val checkOut = if (hotel.endDate.isNotBlank() && hotel.endDate > hotel.date) {
                    hotel.endDate
                } else {
                    TravelDateUtils.addDays(hotel.date, 1)
                }
                val nights = TravelDateUtils.daysBetween(hotel.date, checkOut).coerceAtLeast(1)
                val spanLabel = "${TravelDateUtils.formatShortMonthDay(hotel.date)} 〜 ${TravelDateUtils.formatShortMonthDay(checkOut)}（${nights}泊）"
                sb.appendLine("  <div class=\"card\">")
                sb.appendLine("    <div class=\"badge-row\">")
                sb.appendLine("      <span class=\"badge badge-accent\">${esc(spanLabel)}</span>")
                if (hotel.time.isNotBlank()) {
                    sb.appendLine("      <span class=\"badge\">IN ${esc(hotel.time)}</span>")
                }
                sb.appendLine("    </div>")
                sb.appendLine("    <div class=\"card-title\">${esc(hotel.title)}</div>")
                if (hotel.confirmationCode.isNotBlank()) {
                    sb.appendLine("    <div class=\"meta-line\"><strong>予約番号：</strong><span class=\"mono\">${esc(hotel.confirmationCode)}</span></div>")
                }
                if (hotel.seatOrRoom.isNotBlank()) {
                    sb.appendLine("    <div class=\"meta-line\"><strong>部屋・プラン：</strong>${esc(hotel.seatOrRoom)}</div>")
                }
                if (hotel.provider.isNotBlank()) {
                    sb.appendLine("    <div class=\"meta-line\"><strong>予約サイト：</strong>${esc(hotel.provider)}</div>")
                }
                if (hotel.location.isNotBlank()) {
                    sb.appendLine("    <div class=\"meta-line\"><strong>場所：</strong><a class=\"map-link\" href=\"${appleMapsUrl(hotel.location)}\">${esc(hotel.location)}</a></div>")
                }
                if (hotel.memo.isNotBlank()) {
                    sb.appendLine("    <div class=\"memo\">${escMultiline(hotel.memo)}</div>")
                }
                sb.appendLine("  </div>")
            }
        }
        sb.appendLine("</section>")

        // Section 2: Itinerary Timeline
        sb.appendLine("<section id=\"itinerary\" class=\"section\">")
        sb.appendLine("  <h2 class=\"sec-title\">🗓 日別旅程タイムライン（${resolvedEvents.size}件）</h2>")
        if (eventsByDate.isEmpty()) {
            sb.appendLine("  <p class=\"empty\">旅程の予定はまだ登録されていません。</p>")
        } else {
            eventsByDate.keys.sorted().forEach { dateIso ->
                val dayNum = if (TravelDateUtils.isValidDate(trip.startDate)) {
                    TravelDateUtils.daysBetween(trip.startDate, dateIso) + 1
                } else 0
                val dayHeading = buildString {
                    if (dayNum >= 1) append("DAY $dayNum ・ ")
                    append(TravelDateUtils.formatFullJapaneseDate(dateIso))
                }
                val dayHotels = hotels.filter { h ->
                    if (h.endDate.isNotBlank() && h.endDate > h.date) {
                        dateIso >= h.date && dateIso < h.endDate
                    } else {
                        h.date == dateIso
                    }
                }
                sb.appendLine("  <div class=\"day-block\">")
                sb.appendLine("    <div class=\"day-header\">${esc(dayHeading)}</div>")
                dayHotels.forEach { h ->
                    sb.appendLine("    <div class=\"day-hotel\">🏨 宿泊：${esc(h.title)}</div>")
                }
                eventsByDate[dateIso].orEmpty().forEach { item ->
                    val ev = item.event
                    val timeRange = item.localEndTime?.let { "${item.localStartTime}〜$it" } ?: item.localStartTime
                    sb.appendLine("    <div class=\"timeline-item\">")
                    sb.appendLine("      <div class=\"tl-head\">")
                    sb.appendLine("        <span class=\"time-pill\">${esc(timeRange)}</span>")
                    sb.appendLine("        <span class=\"badge\">${esc(ev.resolvedCategory.labelJa)}</span>")
                    if (TravelTimeZoneUtils.hasTimeDifferenceFromJst(tripTz, item.localDateIso)) {
                        sb.appendLine("        <span class=\"jst-note\">日本 ${esc(item.jstStartTime)}</span>")
                    }
                    sb.appendLine("      </div>")
                    sb.appendLine("      <div class=\"card-title\">${esc(ev.title)}</div>")
                    if (ev.location.isNotBlank()) {
                        sb.appendLine("      <div class=\"meta-line\">📍 <a class=\"map-link\" href=\"${appleMapsUrl(ev.location)}\">${esc(ev.location)}</a></div>")
                    }
                    if (ev.memo.isNotBlank()) {
                        sb.appendLine("      <div class=\"memo\">${escMultiline(ev.memo)}</div>")
                    }
                    sb.appendLine("    </div>")
                }
                sb.appendLine("  </div>")
            }
        }
        sb.appendLine("</section>")

        // Section 3: Packing List
        sb.appendLine("<section id=\"packing\" class=\"section\">")
        sb.appendLine("  <h2 class=\"sec-title\">🧳 持ち物リスト（準備 ${preparedCount}/${snapshot.packingItems.size} ・ 荷入れ ${packedCount}/${snapshot.packingItems.size}）</h2>")
        if (snapshot.packingItems.isEmpty()) {
            sb.appendLine("  <p class=\"empty\">持ち物はまだ登録されていません。</p>")
        } else {
            PackingCategory.entries.forEach { cat ->
                val items = snapshot.packingItems.filter { it.resolvedCategory == cat }
                if (items.isNotEmpty()) {
                    val catPrepared = items.count { it.prepared }
                    val catPacked = items.count { it.packed }
                    sb.appendLine("  <div class=\"card\">")
                    sb.appendLine("    <div class=\"sub-title\">${esc(cat.labelJa)}（準備 ${catPrepared}/${items.size} ・ 荷入れ ${catPacked}/${items.size}）</div>")
                    sb.appendLine("    <ul class=\"check-list\">")
                    items.forEach { item ->
                        val prepMark = if (item.prepared) "☑" else "☐"
                        val packMark = if (item.packed) "☑" else "☐"
                        val cls = if (item.isFullyDone) "check-item done" else "check-item"
                        val qty = if (item.quantityInt > 1) " ×${item.quantityInt}" else ""
                        sb.append("      <li class=\"$cls\">")
                        sb.append("<span class=\"chk-dual\"><span class=\"chk-pill ${if (item.prepared) "chk-on" else ""}\">準$prepMark</span><span class=\"chk-pill ${if (item.packed) "chk-pack-on" else ""}\">入$packMark</span></span> ")
                        sb.append("<span class=\"chk-name\">${esc(item.name)}${esc(qty)}</span>")
                        if (item.essential) sb.append(" <span class=\"tag-essential\">必須</span>")
                        if (item.assigneeName.isNotBlank()) sb.append(" <span class=\"tag-who\">${esc(item.assigneeName)}</span>")
                        if (item.note.isNotBlank()) sb.append("<div class=\"item-note\">${esc(item.note)}</div>")
                        sb.appendLine("</li>")
                    }
                    sb.appendLine("    </ul>")
                    sb.appendLine("  </div>")
                }
            }
        }
        sb.appendLine("</section>")

        // Section 4: Bookings & Prep Tasks
        sb.appendLine("<section id=\"manage\" class=\"section\">")
        sb.appendLine("  <h2 class=\"sec-title\">📋 予約・出発前の準備</h2>")
        if (otherBookings.isEmpty() && snapshot.prepTasks.isEmpty()) {
            sb.appendLine("  <p class=\"empty\">予約・準備タスクはまだ登録されていません。</p>")
        } else {
            if (otherBookings.isNotEmpty()) {
                sb.appendLine("  <div class=\"card\">")
                sb.appendLine("    <div class=\"sub-title\">航空券・交通・チケット予約（${otherBookings.size}件）</div>")
                otherBookings.forEach { b ->
                    sb.appendLine("    <div class=\"booking-row\">")
                    sb.appendLine("      <div class=\"badge-row\">")
                    sb.appendLine("        <span class=\"badge badge-accent\">${esc(b.resolvedType.labelJa)}</span>")
                    if (b.date.isNotBlank()) {
                        val dt = buildString {
                            append(TravelDateUtils.formatShortMonthDay(b.date))
                            if (b.time.isNotBlank()) append(" ${b.time}")
                        }
                        sb.appendLine("        <span class=\"badge\">${esc(dt)}</span>")
                    }
                    sb.appendLine("      </div>")
                    sb.appendLine("      <div class=\"card-title\">${esc(b.title)}</div>")
                    if (b.confirmationCode.isNotBlank()) {
                        sb.appendLine("      <div class=\"meta-line\">予約番号：<span class=\"mono\">${esc(b.confirmationCode)}</span></div>")
                    }
                    if (b.seatOrRoom.isNotBlank()) {
                        sb.appendLine("      <div class=\"meta-line\">座席・詳細：${esc(b.seatOrRoom)}</div>")
                    }
                    if (b.location.isNotBlank()) {
                        sb.appendLine("      <div class=\"meta-line\">場所：${esc(b.location)}</div>")
                    }
                    if (b.memo.isNotBlank()) {
                        sb.appendLine("      <div class=\"memo\">${escMultiline(b.memo)}</div>")
                    }
                    sb.appendLine("    </div>")
                }
                sb.appendLine("  </div>")
            }

            if (snapshot.prepTasks.isNotEmpty()) {
                val donePrep = snapshot.prepTasks.count { it.completed }
                sb.appendLine("  <div class=\"card\">")
                sb.appendLine("    <div class=\"sub-title\">出発前の準備タスク（${donePrep}/${snapshot.prepTasks.size} 完了）</div>")
                sb.appendLine("    <ul class=\"check-list\">")
                snapshot.prepTasks.forEach { task ->
                    val mark = if (task.completed) "☑" else "☐"
                    val cls = if (task.completed) "check-item done" else "check-item"
                    sb.append("      <li class=\"$cls\"><span class=\"chk\">$mark</span>")
                    sb.append("<span class=\"badge\">${esc(task.resolvedTiming.shortLabelJa)}</span> ")
                    sb.append("<span class=\"chk-name\">${esc(task.title)}</span>")
                    if (task.assigneeName.isNotBlank()) sb.append(" <span class=\"tag-who\">${esc(task.assigneeName)}</span>")
                    if (task.note.isNotBlank()) sb.append("<div class=\"item-note\">${esc(task.note)}</div>")
                    sb.appendLine("</li>")
                }
                sb.appendLine("    </ul>")
                sb.appendLine("  </div>")
            }
        }
        sb.appendLine("</section>")

        // Section 5: California 3 Parks Plan
        if (activeParkSpots.isNotEmpty()) {
            sb.appendLine("<section id=\"parks\" class=\"section\">")
            sb.appendLine("  <h2 class=\"sec-title\">🎢 カリフォルニア3パーク攻略リスト（${activeParkSpots.size}件）</h2>")
            CaliforniaParkId.entries.forEach { park ->
                val parkSpots = activeParkSpots.filter { it.first.parkId == park }
                if (parkSpots.isNotEmpty()) {
                    sb.appendLine("  <div class=\"card\">")
                    sb.appendLine("    <div class=\"sub-title\">${esc(park.fullNameJa)}（${parkSpots.size}件）</div>")
                    parkSpots.forEach { (spot, status, memo) ->
                        sb.appendLine("    <div class=\"park-row\">")
                        sb.appendLine("      <div class=\"badge-row\">")
                        sb.appendLine("        <span class=\"badge badge-accent\">${esc(status.labelJa)}</span>")
                        sb.appendLine("        <span class=\"badge\">${esc(spot.passTag)}</span>")
                        sb.appendLine("        <span class=\"badge\">${esc(spot.landJa)}</span>")
                        sb.appendLine("      </div>")
                        sb.appendLine("      <div class=\"card-title\">${esc(spot.titleJa)}</div>")
                        sb.appendLine("      <div class=\"meta-line\">${esc(spot.tipJa)}</div>")
                        if (memo.isNotBlank()) {
                            sb.appendLine("      <div class=\"memo\">メモ：${escMultiline(memo)}</div>")
                        }
                        sb.appendLine("    </div>")
                    }
                    sb.appendLine("  </div>")
                }
            }
            sb.appendLine("</section>")
        }

        // Section 6: Journal & Trip Notes
        if (sortedJournals.isNotEmpty() || trip.notes.isNotBlank()) {
            sb.appendLine("<section id=\"journal\" class=\"section\">")
            sb.appendLine("  <h2 class=\"sec-title\">📖 旅ログ・旅行メモ</h2>")
            if (trip.notes.isNotBlank()) {
                sb.appendLine("  <div class=\"card\">")
                sb.appendLine("    <div class=\"sub-title\">📌 旅行メモ</div>")
                sb.appendLine("    <div class=\"memo\">${escMultiline(trip.notes.trim())}</div>")
                sb.appendLine("  </div>")
            }
            sortedJournals.forEach { entry ->
                val stars = "★".repeat(entry.ratingInt) + "☆".repeat(5 - entry.ratingInt)
                sb.appendLine("  <div class=\"card\">")
                sb.appendLine("    <div class=\"badge-row\">")
                if (entry.date.isNotBlank()) {
                    sb.appendLine("      <span class=\"badge\">${esc(TravelDateUtils.formatShortMonthDay(entry.date))}</span>")
                }
                sb.appendLine("      <span class=\"badge badge-accent\">${esc(entry.resolvedMood.labelJa)}</span>")
                sb.appendLine("      <span class=\"stars\">$stars</span>")
                sb.appendLine("    </div>")
                sb.appendLine("    <div class=\"card-title\">${esc(entry.title)}</div>")
                if (entry.location.isNotBlank()) {
                    sb.appendLine("    <div class=\"meta-line\">📍 ${esc(entry.location)}</div>")
                }
                if (entry.content.isNotBlank()) {
                    sb.appendLine("    <div class=\"memo\">${escMultiline(entry.content)}</div>")
                }
                if (entry.authorName.isNotBlank()) {
                    sb.appendLine("    <div class=\"author\">記録：${esc(entry.authorName)}</div>")
                }
                sb.appendLine("  </div>")
            }
            sb.appendLine("</section>")
        }

        sb.appendLine("<footer class=\"footer\">旅じたく で作成されたオフラインしおり（JavaScript不要・全端末閲覧対応）</footer>")
        sb.appendLine("</div>")
        sb.appendLine("</body>")
        sb.appendLine("</html>")
        return sb.toString()
    }

    private fun buildCss(accentHex: String, softBgHex: String): String = """
        * { box-sizing: border-box; }
        html, body {
          margin: 0;
          padding: 0;
          background-color: #F6F5F1;
          color: #1C1B1F;
          font-family: -apple-system, BlinkMacSystemFont, "Hiragino Sans", "Hiragino Kaku Gothic ProN", "Yu Gothic", "Noto Sans JP", sans-serif;
          font-size: 15px;
          line-height: 1.6;
          -webkit-text-size-adjust: 100%;
        }
        .page {
          max-width: 720px;
          margin: 0 auto;
          padding: 16px 14px 40px;
        }
        .hero {
          background-color: $accentHex;
          color: #FFFFFF;
          border-radius: 18px;
          padding: 20px 18px;
          margin-bottom: 14px;
        }
        .hero-kicker {
          font-size: 11px;
          letter-spacing: 0.1em;
          opacity: 0.85;
          font-weight: 700;
        }
        .hero-title {
          margin: 6px 0 10px;
          font-size: 24px;
          line-height: 1.3;
          font-weight: 800;
          color: #FFFFFF;
        }
        .hero-meta { margin-bottom: 10px; }
        .hero-pill {
          display: inline-block;
          background-color: rgba(255,255,255,0.20);
          color: #FFFFFF;
          padding: 4px 10px;
          border-radius: 999px;
          font-size: 13px;
          margin: 0 6px 6px 0;
        }
        .kpi-row { margin-top: 4px; }
        .kpi {
          display: inline-block;
          background-color: #FFFFFF;
          color: $accentHex;
          padding: 3px 10px;
          border-radius: 999px;
          font-size: 12px;
          font-weight: 700;
          margin: 0 6px 6px 0;
        }
        .toc {
          background-color: #FFFFFF;
          border: 1px solid #E3E1DA;
          border-radius: 14px;
          padding: 10px 12px 4px;
          margin-bottom: 18px;
        }
        .toc-link {
          display: inline-block;
          text-decoration: none;
          background-color: $softBgHex;
          color: $accentHex;
          font-size: 13px;
          font-weight: 700;
          padding: 6px 11px;
          border-radius: 999px;
          margin: 0 6px 6px 0;
        }
        .section { margin-bottom: 22px; }
        .sec-title {
          font-size: 18px;
          font-weight: 800;
          color: #1C1B1F;
          margin: 0 0 10px;
          padding-bottom: 6px;
          border-bottom: 2px solid $accentHex;
        }
        .card {
          background-color: #FFFFFF;
          border: 1px solid #E3E1DA;
          border-radius: 14px;
          padding: 14px;
          margin-bottom: 10px;
        }
        .day-block {
          background-color: #FFFFFF;
          border: 1px solid #E3E1DA;
          border-radius: 14px;
          margin-bottom: 12px;
          overflow: hidden;
        }
        .day-header {
          background-color: $softBgHex;
          color: $accentHex;
          font-weight: 800;
          font-size: 14px;
          padding: 10px 14px;
          border-bottom: 1px solid #E3E1DA;
        }
        .day-hotel {
          background-color: #FFF8EE;
          color: #8A5300;
          font-size: 13px;
          font-weight: 700;
          padding: 7px 14px;
          border-bottom: 1px solid #F0E4CE;
        }
        .timeline-item {
          padding: 12px 14px;
          border-bottom: 1px solid #EFECE5;
        }
        .timeline-item:last-child { border-bottom: none; }
        .tl-head, .badge-row { margin-bottom: 5px; }
        .time-pill {
          display: inline-block;
          background-color: $accentHex;
          color: #FFFFFF;
          font-weight: 700;
          font-size: 12px;
          padding: 2px 9px;
          border-radius: 6px;
          margin-right: 6px;
        }
        .badge {
          display: inline-block;
          background-color: #EFECE5;
          color: #49454F;
          font-size: 12px;
          font-weight: 600;
          padding: 2px 8px;
          border-radius: 6px;
          margin: 0 5px 4px 0;
        }
        .badge-accent {
          background-color: $softBgHex;
          color: $accentHex;
        }
        .jst-note {
          font-size: 12px;
          color: #6B6872;
        }
        .card-title {
          font-size: 16px;
          font-weight: 700;
          color: #1C1B1F;
          margin-bottom: 4px;
        }
        .sub-title {
          font-size: 14px;
          font-weight: 800;
          color: $accentHex;
          margin-bottom: 8px;
        }
        .meta-line {
          font-size: 13px;
          color: #49454F;
          margin-top: 3px;
        }
        .memo {
          margin-top: 6px;
          padding: 8px 10px;
          background-color: #FAF9F6;
          border-left: 3px solid $accentHex;
          border-radius: 6px;
          font-size: 13px;
          color: #36343B;
        }
        .mono {
          font-family: Menlo, Consolas, monospace;
          font-weight: 700;
          letter-spacing: 0.04em;
        }
        .map-link {
          color: $accentHex;
          text-decoration: underline;
        }
        .check-list {
          list-style: none;
          padding: 0;
          margin: 0;
        }
        .check-item {
          padding: 6px 0;
          border-bottom: 1px dashed #ECE9E2;
          font-size: 14px;
        }
        .check-item:last-child { border-bottom: none; }
        .check-item.done .chk-name {
          text-decoration: line-through;
          color: #8A8791;
        }
        .chk {
          display: inline-block;
          width: 22px;
          font-weight: 700;
          color: $accentHex;
        }
        .chk-dual {
          display: inline-block;
          margin-right: 4px;
        }
        .chk-pill {
          display: inline-block;
          font-size: 11px;
          font-weight: 700;
          padding: 1px 5px;
          border-radius: 5px;
          margin-right: 3px;
          background-color: #EFECE5;
          color: #5C5863;
        }
        .chk-pill.chk-on {
          background-color: $softBgHex;
          color: $accentHex;
        }
        .chk-pill.chk-pack-on {
          background-color: #E3F4EA;
          color: #166534;
        }
        .tag-essential {
          display: inline-block;
          background-color: #FDECE8;
          color: #B4381E;
          font-size: 11px;
          font-weight: 700;
          padding: 1px 6px;
          border-radius: 5px;
        }
        .tag-who {
          display: inline-block;
          background-color: #EAEFF8;
          color: #2E4B8E;
          font-size: 11px;
          font-weight: 700;
          padding: 1px 6px;
          border-radius: 5px;
        }
        .item-note {
          font-size: 12px;
          color: #6B6872;
          margin: 2px 0 0 22px;
        }
        .booking-row, .park-row {
          padding: 10px 0;
          border-bottom: 1px solid #EFECE5;
        }
        .booking-row:last-child, .park-row:last-child { border-bottom: none; padding-bottom: 0; }
        .stars { color: #C27D1A; font-size: 13px; font-weight: 700; }
        .author { font-size: 12px; color: #6B6872; margin-top: 6px; text-align: right; }
        .empty {
          font-size: 13px;
          color: #77747E;
          background-color: #FFFFFF;
          border: 1px dashed #D6D3CB;
          border-radius: 12px;
          padding: 12px 14px;
          margin: 0;
        }
        .footer {
          text-align: center;
          font-size: 12px;
          color: #7A7780;
          margin-top: 24px;
          padding-top: 12px;
          border-top: 1px solid #E3E1DA;
        }
        @media print {
          body { background-color: #FFFFFF; }
          .toc { display: none; }
          .card, .day-block { break-inside: avoid; }
        }
    """.trimIndent()

    private fun themeHex(theme: TripThemeColor): String = when (theme) {
        TripThemeColor.TEAL -> "#0F7A7A"
        TripThemeColor.TERRACOTTA -> "#C85A32"
        TripThemeColor.INDIGO -> "#3B52A8"
        TripThemeColor.SAGE -> "#3E7A56"
        TripThemeColor.AMBER -> "#B56F12"
    }

    private fun themeSoftHex(theme: TripThemeColor): String = when (theme) {
        TripThemeColor.TEAL -> "#E5F3F3"
        TripThemeColor.TERRACOTTA -> "#FCECE6"
        TripThemeColor.INDIGO -> "#E9EDFA"
        TripThemeColor.SAGE -> "#E8F4EC"
        TripThemeColor.AMBER -> "#FBF1E1"
    }

    private fun appleMapsUrl(query: String): String {
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
        return "https://maps.apple.com/?q=$encoded"
    }

    private fun esc(raw: String): String = buildString(raw.length + 16) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun escMultiline(raw: String): String =
        esc(raw).replace("\r\n", "<br>").replace("\n", "<br>").replace("\r", "<br>")
}
