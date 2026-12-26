package com.example.data

import androidx.compose.ui.graphics.Color

enum class CaliforniaParkId(
    val shortLabelJa: String,
    val fullNameJa: String,
    val englishName: String,
    val cityLabel: String,
    val lat: Double,
    val lon: Double,
    val accentColor: Color,
    val passSystemName: String,
    val quickSummary: String
) {
    DLR(
        shortLabelJa = "ディズニーランド",
        fullNameJa = "カリフォルニア・ディズニーランド・パーク",
        englishName = "Disneyland Park",
        cityLabel = "アナハイム",
        lat = 33.8121,
        lon = -117.9190,
        accentColor = Color(0xFF1E5AA8),
        passSystemName = "Lightning Lane Multi / Single Pass",
        quickSummary = "ウォルトが唯一完成を見届けた元祖ディズニーランド。スター・ウォーズ：ギャラクシーズ・エッジやインディ・ジョーンズなど名作が凝縮。"
    ),
    DCA(
        shortLabelJa = "DCA",
        fullNameJa = "ディズニー・カリフォルニア・アドベンチャー",
        englishName = "Disney California Adventure Park",
        cityLabel = "アナハイム",
        lat = 33.8062,
        lon = -117.9205,
        accentColor = Color(0xFFD65A28),
        passSystemName = "Lightning Lane Multi / Single Pass",
        quickSummary = "ディズニーランドの目の前！カーズランド、アベンジャーズ・キャンパス、ピクサー・ピアなどカリフォルニア限定エリアが満載。"
    ),
    USH(
        shortLabelJa = "ユニバーサル",
        fullNameJa = "ユニバーサル・スタジオ・ハリウッド",
        englishName = "Universal Studios Hollywood",
        cityLabel = "ハリウッド / LA",
        lat = 34.1381,
        lon = -118.3534,
        accentColor = Color(0xFF0F7A6A),
        passSystemName = "Universal Express / Early Access",
        quickSummary = "本物の映画撮影所を巡るスタジオ・ツアーと、スーパー・ニンテンドー・ワールド、ハリー・ポッターが人気。アッパーとロワーの2層構造。"
    );

    companion object {
        fun fromRaw(raw: String): CaliforniaParkId =
            entries.firstOrNull { it.name == raw } ?: DLR
    }
}

enum class ParkSpotCategory(val labelJa: String) {
    RIDE("アトラクション"),
    SHOW("ショー・パレード"),
    FOOD("グルメ・カフェ")
}

enum class ParkPlanStatus(val labelJa: String) {
    NONE("未設定"),
    WANT("気になる"),
    MUST("絶対行く"),
    DONE("体験済");

    fun nextCycle(): ParkPlanStatus = when (this) {
        NONE -> MUST
        MUST -> WANT
        WANT -> DONE
        DONE -> NONE
    }

    companion object {
        fun fromRaw(raw: String): ParkPlanStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

data class CaliforniaParkSpot(
    val id: String,
    val parkId: CaliforniaParkId,
    val titleJa: String,
    val titleEn: String,
    val landJa: String,
    val category: ParkSpotCategory,
    val passTag: String,
    val heightInfo: String,
    val tipJa: String,
    val lat: Double,
    val lon: Double,
    val suggestedDurationMin: Int = 45
)

data class CaliforniaStrategyCard(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val bulletPoints: List<String>,
    val aiPrompt: String
)

object CaliforniaParksCatalog {

    val spots: List<CaliforniaParkSpot> = listOf(
        // --- Disneyland Park (DLR) ---
        CaliforniaParkSpot(
            id = "dlr_rise",
            parkId = CaliforniaParkId.DLR,
            titleJa = "スター・ウォーズ：ライズ・オブ・ザ・レジスタンス",
            titleEn = "Star Wars: Rise of the Resistance",
            landJa = "ギャラクシーズ・エッジ",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Single Pass",
            heightInfo = "102cm以上",
            tipJa = "最人気＆システム調整が起きやすいので、開園直後か午前中の早めの体験がおすすめ。待ち時間60分以下なら狙い目。",
            lat = 33.8147,
            lon = -117.9234,
            suggestedDurationMin = 60
        ),
        CaliforniaParkSpot(
            id = "dlr_indy",
            parkId = CaliforniaParkId.DLR,
            titleJa = "インディ・ジョーンズ・アドベンチャー",
            titleEn = "Indiana Jones Adventure",
            landJa = "アドベンチャーランド",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi Pass",
            heightInfo = "117cm以上",
            tipJa = "日本版とはストーリーが異なる本家バージョン！LL Multi Passは午前中に早い枠を取っておくと効率的。",
            lat = 33.8114,
            lon = -117.9204,
            suggestedDurationMin = 40
        ),
        CaliforniaParkSpot(
            id = "dlr_space",
            parkId = CaliforniaParkId.DLR,
            titleJa = "スペース・マウンテン",
            titleEn = "Space Mountain",
            landJa = "トゥモローランド",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "2人並びの座席＆音響付きで爽快感抜群。シングルライダー対応日なら大幅短縮できます。",
            lat = 33.8113,
            lon = -117.9173,
            suggestedDurationMin = 40
        ),
        CaliforniaParkSpot(
            id = "dlr_matterhorn",
            parkId = CaliforniaParkId.DLR,
            titleJa = "マッターホルン・ボブスレー",
            titleEn = "Matterhorn Bobsleds",
            landJa = "ファンタジーランド",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "107cm以上",
            tipJa = "カリフォルニア限定の元祖コースター！シングルライダーが非常に回転が早く穴場です。",
            lat = 33.8132,
            lon = -117.9178,
            suggestedDurationMin = 30
        ),
        CaliforniaParkSpot(
            id = "dlr_tiana",
            parkId = CaliforniaParkId.DLR,
            titleJa = "ティアナのバイユー・アドベンチャー",
            titleEn = "Tiana's Bayou Adventure",
            landJa = "バイユー・カントリー",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "前列はかなり濡れるので、暖かい昼間の時間帯＋ポンチョや防水スマホケースがあると安心！",
            lat = 33.8122,
            lon = -117.9228,
            suggestedDurationMin = 45
        ),
        CaliforniaParkSpot(
            id = "dlr_runaway",
            parkId = CaliforniaParkId.DLR,
            titleJa = "ミッキー＆ミニーのランナウェイ・レイルウェイ",
            titleEn = "Mickey & Minnie's Runaway Railway",
            landJa = "トゥーンタウン",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi Pass",
            heightInfo = "身長制限なし",
            tipJa = "日本未上陸！キューライン（待機列）の映画小道具展示まで楽しいので一度はスタンバイも◎。",
            lat = 33.8156,
            lon = -117.9188,
            suggestedDurationMin = 40
        ),
        CaliforniaParkSpot(
            id = "dlr_pirates",
            parkId = CaliforniaParkId.DLR,
            titleJa = "カリブの海賊（元祖ロング版）",
            titleEn = "Pirates of the Caribbean",
            landJa = "ニューオーリンズ・スクエア",
            category = ParkSpotCategory.RIDE,
            passTag = "スタンバイ回転早め",
            heightInfo = "身長制限なし",
            tipJa = "東京より約2倍の長さ＆2回の落下がある名作。回転が早いので午後の混雑時にも組み込みやすい。",
            lat = 33.8112,
            lon = -117.9212,
            suggestedDurationMin = 30
        ),
        CaliforniaParkSpot(
            id = "dlr_fantasmic",
            parkId = CaliforniaParkId.DLR,
            titleJa = "ファンタズミック！＆ナイト花火",
            titleEn = "Fantasmic! & Fireworks",
            landJa = "アメリカ河 / お城前",
            category = ParkSpotCategory.SHOW,
            passTag = "ダイニングパッケージあり",
            heightInfo = "全員OK",
            tipJa = "2回目公演の方が空いています。花火は風の影響で中止になることもあるため、初日の夜に優先して見るのが鉄則！",
            lat = 33.8118,
            lon = -117.9214,
            suggestedDurationMin = 50
        ),
        CaliforniaParkSpot(
            id = "dlr_food_bengal",
            parkId = CaliforniaParkId.DLR,
            titleJa = "ベンガル・バーベキュー＆ドール・ホイップ",
            titleEn = "Bengal Barbecue / Tropical Hideaway",
            landJa = "アドベンチャーランド",
            category = ParkSpotCategory.FOOD,
            passTag = "モバイルオーダー推奨",
            heightInfo = "食べ歩き",
            tipJa = "串焼き（バンヤン・ビーフ等）とパイナップルソフト「ドール・ホイップ」は定番人気！公式アプリで事前モバイルオーダーを。",
            lat = 33.8115,
            lon = -117.9200,
            suggestedDurationMin = 30
        ),

        // --- Disney California Adventure (DCA) ---
        CaliforniaParkSpot(
            id = "dca_radiator",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ラジエーター・スプリングス・レーサー",
            titleEn = "Radiator Springs Racers",
            landJa = "カーズランド",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Single / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "DCA一番人気！隣り合わせじゃなくてもよければSingle Riderで15〜25分に短縮可能。夕暮れ〜夜のネオン点灯時も最高。",
            lat = 33.8055,
            lon = -117.9173,
            suggestedDurationMin = 50
        ),
        CaliforniaParkSpot(
            id = "dca_guardians",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ガーディアンズ・オブ・ギャラクシー：ミッション・ブレイクアウト！",
            titleEn = "Guardians of the Galaxy - Mission: BREAKOUT!",
            landJa = "アベンジャーズ・キャンパス",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi Pass",
            heightInfo = "102cm以上",
            tipJa = "音楽に合わせて上下に跳ねる超爽快フリーフォール！曲は全6曲ランダムなので何度乗っても楽しい。",
            lat = 33.8069,
            lon = -117.9171,
            suggestedDurationMin = 40
        ),
        CaliforniaParkSpot(
            id = "dca_incredicoaster",
            parkId = CaliforniaParkId.DCA,
            titleJa = "インクレディコースター",
            titleEn = "Incredicoaster",
            landJa = "ピクサー・ピア",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "122cm以上",
            tipJa = "0→88km/h急発進＆360度ループの本格派ジェットコースター。シングルライダー活用で待ち時間激減！",
            lat = 33.8045,
            lon = -117.9212,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "dca_webslingers",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ウェブ・スリンガーズ：スパイダーマン・アドベンチャー",
            titleEn = "WEB SLINGERS: A Spider-Man Adventure",
            landJa = "アベンジャーズ・キャンパス",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "身長制限なし",
            tipJa = "手首からクモの糸を出す体感シューティング！腕が疲れるのでリズムよく狙うのが高得点のコツ。",
            lat = 33.8068,
            lon = -117.9182,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "dca_soarin",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ソアリン・アラウンド・ザ・ワールド",
            titleEn = "Soarin' Around the World",
            landJa = "グリズリー・ピーク",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "東京より待ち時間が短め！キャストに「Section B, Row 1」をリクエストすると歪みのない特等席で楽しめます。",
            lat = 33.8083,
            lon = -117.9199,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "dca_toystory",
            parkId = CaliforniaParkId.DCA,
            titleJa = "トイ・ストーリー・ミッドウェイ・マニア！",
            titleEn = "Toy Story Midway Mania!",
            landJa = "ピクサー・ピア",
            category = ParkSpotCategory.RIDE,
            passTag = "LL Multi Pass",
            heightInfo = "身長制限なし",
            tipJa = "家族や同行者とのスコア対決にぴったり。夕方以降は待ち時間が落ち着きやすいです。",
            lat = 33.8048,
            lon = -117.9216,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "dca_worldofcolor",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ワールド・オブ・カラー",
            titleEn = "World of Color",
            landJa = "パラダイス・ベイ",
            category = ParkSpotCategory.SHOW,
            passTag = "正午12:00 バーチャルキュー",
            heightInfo = "全員OK",
            tipJa = "正午12時に公式アプリで無料の鑑賞エリア（Virtual Queue）を取得しましょう！水しぶき対策に上着があると安心。",
            lat = 33.8054,
            lon = -117.9222,
            suggestedDurationMin = 45
        ),
        CaliforniaParkSpot(
            id = "dca_food_lamplight",
            parkId = CaliforniaParkId.DCA,
            titleJa = "ランプライト・ラウンジ／サン・フランソウキョウ",
            titleEn = "Lamplight Lounge / San Fransokyo Square",
            landJa = "ピクサー・ピア周辺",
            category = ParkSpotCategory.FOOD,
            passTag = "事前予約 or ウォークアップ",
            heightInfo = "食事・休憩",
            tipJa = "名物ロブスター・ナチョスやベイマックスのエリアのクラムチャウダー入りサワードウブレッドが大人気！",
            lat = 33.8059,
            lon = -117.9209,
            suggestedDurationMin = 60
        ),

        // --- Universal Studios Hollywood (USH) ---
        CaliforniaParkSpot(
            id = "ush_mariokart",
            parkId = CaliforniaParkId.USH,
            titleJa = "マリオカート：クッパの挑戦状",
            titleEn = "Mario Kart: Bowser's Challenge",
            landJa = "スーパー・ニンテンドー・ワールド（ロワーロット）",
            category = ParkSpotCategory.RIDE,
            passTag = "Early Access / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "最混雑エリア！Early Accessチケット（開園1時間前入場）を買うか、開園直後に長いエスカレーターで一気にロワーロットへ直行が王道。",
            lat = 34.1394,
            lon = -118.3568,
            suggestedDurationMin = 60
        ),
        CaliforniaParkSpot(
            id = "ush_studiotour",
            parkId = CaliforniaParkId.USH,
            titleJa = "ワールド・フェイマス・スタジオ・ツアー",
            titleEn = "World-Famous Studio Tour",
            landJa = "アッパーロット",
            category = ParkSpotCategory.RIDE,
            passTag = "Express対応・所要約60分",
            heightInfo = "身長制限なし",
            tipJa = "ハリウッド限定の名物！本物の映画セット＆キングコング3D・ジョーズ・ワイルドスピードを体験。左側座席が見どころ多め＆最終出発時刻に注意。",
            lat = 34.1397,
            lon = -118.3519,
            suggestedDurationMin = 70
        ),
        CaliforniaParkSpot(
            id = "ush_jurassic",
            parkId = CaliforniaParkId.USH,
            titleJa = "ジュラシック・ワールド・ザ・ライド",
            titleEn = "Jurassic World – The Ride",
            landJa = "ロワーロット",
            category = ParkSpotCategory.RIDE,
            passTag = "Express / Single Rider",
            heightInfo = "107cm以上",
            tipJa = "ハリウッド限定のモササウルス水槽＆インドミナス・レックス版！マリオカートと同じロワーロットにあるのでまとめて回るのが鉄則。",
            lat = 34.1404,
            lon = -118.3562,
            suggestedDurationMin = 40
        ),
        CaliforniaParkSpot(
            id = "ush_mummy",
            parkId = CaliforniaParkId.USH,
            titleJa = "リベンジ・オブ・ザ・マミー",
            titleEn = "Revenge of the Mummy – The Ride",
            landJa = "ロワーロット",
            category = ParkSpotCategory.RIDE,
            passTag = "Express / Single Rider（無料ロッカー）",
            heightInfo = "122cm以上",
            tipJa = "屋内高速コースター＆逆走スリル！手荷物は入口横の無料ロッカーに預ける必要あり。",
            lat = 34.1401,
            lon = -118.3554,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "ush_transformers",
            parkId = CaliforniaParkId.USH,
            titleJa = "トランスフォーマー：ザ・ライド 3D",
            titleEn = "Transformers: The Ride-3D",
            landJa = "ロワーロット",
            category = ParkSpotCategory.RIDE,
            passTag = "Express / Single Rider",
            heightInfo = "102cm以上",
            tipJa = "迫力の3Dモーションライド。ロワーロットの3大ライド（マリオ・ジュラシック・マミー）と一緒に攻略すると移動ロスゼロ！",
            lat = 34.1397,
            lon = -118.3557,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "ush_harrypotter",
            parkId = CaliforniaParkId.USH,
            titleJa = "ハリー・ポッター・アンド・ザ・フォービドゥン・ジャーニー",
            titleEn = "Harry Potter and the Forbidden Journey",
            landJa = "ウィザーディング・ワールド（アッパーロット）",
            category = ParkSpotCategory.RIDE,
            passTag = "Express / Single Rider",
            heightInfo = "122cm以上",
            tipJa = "ホグワーツ城内を歩くだけでも感動。夕方は空いてくるので、朝はロワーロット→午後にハリポタ＆バタービールがスムーズ。",
            lat = 34.1376,
            lon = -118.3547,
            suggestedDurationMin = 45
        ),
        CaliforniaParkSpot(
            id = "ush_pets",
            parkId = CaliforniaParkId.USH,
            titleJa = "ザ・シークレット・ライフ・オブ・ペッツ",
            titleEn = "The Secret Life of Pets: Off the Leash",
            landJa = "アッパーロット",
            category = ParkSpotCategory.RIDE,
            passTag = "Express対応",
            heightInfo = "86cm以上",
            tipJa = "ハリウッド限定の可愛すぎるダークライド！カメラが自分を子犬に変身させてくれる演出が人気。",
            lat = 34.1369,
            lon = -118.3527,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "ush_waterworld",
            parkId = CaliforniaParkId.USH,
            titleJa = "ウォーターワールド（スタントショー）",
            titleEn = "WaterWorld",
            landJa = "アッパーロット",
            category = ParkSpotCategory.SHOW,
            passTag = "公演時刻をアプリ確認",
            heightInfo = "全員OK",
            tipJa = "水上バイク＆飛行機突入の大迫力スタント！緑のベンチ（Soak Zone）は本当にびしょ濡れになるので要注意。",
            lat = 34.1366,
            lon = -118.3514,
            suggestedDurationMin = 35
        ),
        CaliforniaParkSpot(
            id = "ush_toadstool",
            parkId = CaliforniaParkId.USH,
            titleJa = "キノピオ・カフェ（Toadstool Cafe）",
            titleEn = "Toadstool Cafe",
            landJa = "スーパー・ニンテンドー・ワールド",
            category = ParkSpotCategory.FOOD,
            passTag = "朝イチQR予約必須",
            heightInfo = "レストラン",
            tipJa = "パーク到着直後（または公式QRリンク）で当日予約枠を確保必須！マリオバーガー＆ティラミスが定番。",
            lat = 34.1392,
            lon = -118.3566,
            suggestedDurationMin = 55
        )
    )

    fun spotsFor(parkId: CaliforniaParkId): List<CaliforniaParkSpot> =
        spots.filter { it.parkId == parkId }

    fun findById(spotId: String): CaliforniaParkSpot? =
        spots.firstOrNull { it.id == spotId }

    val strategyCards: List<CaliforniaStrategyCard> = listOf(
        CaliforniaStrategyCard(
            id = "strat_transit",
            title = "アナハイム ⇔ ユニバーサル移動ガイド",
            badge = "約56km / 45〜90分",
            summary = "ディズニー（アナハイム）とユニバーサル（ハリウッド）はI-5フリーウェイで直結ですが、LAの朝夕ラッシュは渋滞に注意！",
            bulletPoints = listOf(
                "Uber / Lyft：片道約$65〜$110（混雑時変動）。朝7:00前出発か9:30以降だと渋滞回避しやすい",
                "電車（Metrolink＋Metro B線）：アナハイム駅→ユニオン駅→Universal City駅。約90〜110分・格安だが乗換あり",
                "おすすめ動線：ディズニー連泊＋最終日（または初日）にハリウッド／ユニバーサル周辺へ移動すると往復ロスなし"
            ),
            aiPrompt = "アナハイム（ディズニーランド周辺）からユニバーサル・スタジオ・ハリウッドへの一番効率的な移動方法、出発時間の目安、帰りの注意点を教えてください。"
        ),
        CaliforniaStrategyCard(
            id = "strat_passes",
            title = "3パークの有料パス・事前予約チェック",
            badge = "公式アプリ必須",
            summary = "カリフォルニアは「ディズニー公式予約」と「ニンテンドー朝の動き」が勝負を分けます。",
            bulletPoints = listOf(
                "ディズニー：チケット購入後に必ず『パーク入園予約（Park Reservation）』を日付指定で完了",
                "Lightning Lane Multi Pass：入園直後から1つ目を予約可。Single PassはRise of the ResistanceとRadiator Springsの2つが対象",
                "ユニバーサル：スーパー・ニンテンドー・ワールド目当てなら『Early Access Ticket』購入で開園1時間前に入場＆キノピオカフェ予約が超有利"
            ),
            aiPrompt = "カリフォルニアのディズニーランド、DCA、ユニバーサル・スタジオ・ハリウッドで、Lightning LaneやUniversal Express、Early Accessを買うべきか判断基準を教えてください。"
        ),
        CaliforniaStrategyCard(
            id = "strat_weather_gear",
            title = "カリフォルニアの気候・服装＆持ち物コツ",
            badge = "朝晩の寒暖差に注意",
            summary = "日中は日差しが強く半袖でも、日没後は一気に冷え込むのが南カリフォルニアの特徴です。",
            bulletPoints = listOf(
                "羽織れるパーカー／ライトダウン：夜のファンタズミック・花火・ワールドオブカラー待ちに必須",
                "空の水筒（リフィルボトル）：パーク内に無料の冷水給水スポット多数（ペットボトル代を大幅節約）",
                "大容量モバイルバッテリー：公式アプリで待ち時間・LL・モバイルオーダーを頻繁に使うため電池消耗が激しい"
            ),
            aiPrompt = "カリフォルニアのディズニーとユニバーサルに行く時期に合わせたおすすめの服装・持ち物と、パーク内で快適に過ごすコツを教えてください。"
        ),
        CaliforniaStrategyCard(
            id = "strat_hopper",
            title = "ディズニー＆DCA 効率的な回り方（ロープドロップ）",
            badge = "徒歩1分で2パーク往復",
            summary = "アナハイムは2つのディズニーパークの入口が向かい合わせ（徒歩約1分）！",
            bulletPoints = listOf(
                "開園30〜45分前にセキュリティ通過：アナハイムの荷物検査は朝混雑するため早め行動がカギ",
                "パークホッパー利用時は午前11:00以降に両パークを自由に行き来可能",
                "Single Rider（ラジエーター・スペース・マッターホルン・インクレディ・ジュラシック・マリオ）を積極活用すると1日で主要ライドを制覇可能"
            ),
            aiPrompt = "カリフォルニアのディズニーランドとDCAを効率よく回る1日のモデルルート（ロープドロップから夜のショーまで）を提案してください。"
        )
    )

    val californiaStarterPackingItems: List<Triple<String, PackingCategory, String>> = listOf(
        Triple("モバイルバッテリー（大容量）", PackingCategory.GADGETS, "ディズニー＆ユニバ公式アプリを1日中使うため必須"),
        Triple("マイ水筒・空ボトル", PackingCategory.ESSENTIALS, "パーク内無料給水スポット（Refill Station）で活用"),
        Triple("薄手の羽織もの・パーカー", PackingCategory.CLOTHING, "カリフォルニアは昼暑く夜は冷え込むため"),
        Triple("サングラス＆日焼け止め", PackingCategory.TOILETRIES, "南カリフォルニアの強い日差し対策"),
        Triple("歩きやすいスニーカー", PackingCategory.CLOTHING, "1日2万歩以上歩くパーク回遊用"),
        Triple("防水ポンチョ／ジップロック", PackingCategory.OTHER, "ティアナ・ジュラシックワールドの水濡れ対策"),
        Triple("クレジットカード（タッチ決済対応）", PackingCategory.ESSENTIALS, "米国内パークはほぼ完全キャッシュレス")
    )

    val californiaStarterPrepTasks: List<Pair<String, PrepTiming>> = listOf(
        "ESTA（米国電子渡航認証）の申請・承認確認" to PrepTiming.MONTH_BEFORE,
        "Disneyland公式アプリDL＆チケット＋入園日予約（Park Reservation）紐付け" to PrepTiming.MONTH_BEFORE,
        "Universal Studios Hollywood公式アプリDL＆Early Access/Express検討" to PrepTiming.WEEK_BEFORE,
        "Uber / Lyft アプリ登録＆クレジットカード設定（アナハイム⇔ハリウッド移動用）" to PrepTiming.WEEK_BEFORE,
        "海外eSIM / ローミング契約（パーク内アプリ・地図利用に必須）" to PrepTiming.WEEK_BEFORE,
        "カリフォルニア3パークの営業時間・休止アトラクション最終確認" to PrepTiming.DAY_BEFORE
    )
}
