package com.example.data

data class PackingPresetItem(
    val name: String,
    val category: PackingCategory,
    val quantity: Int = 1,
    val essential: Boolean = false,
    val note: String = ""
)

data class PackingPresetPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<PackingPresetItem>
)

data class PrepTaskPreset(
    val title: String,
    val timing: PrepTiming,
    val note: String = ""
)

object TravelPresets {
    val packingPacks: List<PackingPresetPack> = listOf(
        PackingPresetPack(
            id = "basic_domestic",
            title = "基本・国内旅行セット",
            subtitle = "財布・充電器・着替えなど定番10点",
            items = listOf(
                PackingPresetItem("財布・クレジットカード・現金", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("身分証明書・保険証", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("乗車券・チケット・予約控え", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("スマートフォン充電器・ケーブル", PackingCategory.GADGETS, 1, essential = true),
                PackingPresetItem("モバイルバッテリー", PackingCategory.GADGETS, 1, essential = true),
                PackingPresetItem("着替え（トップス・ボトムス）", PackingCategory.CLOTHING, 2, essential = true),
                PackingPresetItem("下着・靴下", PackingCategory.CLOTHING, 2, essential = true),
                PackingPresetItem("歯ブラシ・スキンケア用品", PackingCategory.TOILETRIES, 1),
                PackingPresetItem("常備薬・絆創膏", PackingCategory.TOILETRIES, 1),
                PackingPresetItem("折りたたみ傘・エコバッグ", PackingCategory.OTHER, 1)
            )
        ),
        PackingPresetPack(
            id = "overseas",
            title = "海外旅行セット",
            subtitle = "パスポート・変換プラグ・eSIM確認など",
            items = listOf(
                PackingPresetItem("パスポート（残存期間確認）", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("航空券eチケット・ホテル控え", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("海外旅行保険証書", PackingCategory.ESSENTIALS, 1, essential = true),
                PackingPresetItem("変換プラグ・マルチアダプター", PackingCategory.GADGETS, 1, essential = true),
                PackingPresetItem("eSIM設定 / ポケットWi-Fi", PackingCategory.GADGETS, 1, essential = true),
                PackingPresetItem("機内用ネックピロー・アイマスク", PackingCategory.OTHER, 1),
                PackingPresetItem("液体物用ジッパー袋（100ml以下）", PackingCategory.TOILETRIES, 1)
            )
        ),
        PackingPresetPack(
            id = "onsen_relax",
            title = "温泉・リラックス旅セット",
            subtitle = "湯めぐりバッグ・化粧水・羽織りもの",
            items = listOf(
                PackingPresetItem("温泉用ミニトート・防水ポーチ", PackingCategory.OTHER, 1),
                PackingPresetItem("保湿クリーム・ヘアオイル", PackingCategory.TOILETRIES, 1),
                PackingPresetItem("ヘアゴム・ヘアクリップ", PackingCategory.TOILETRIES, 1),
                PackingPresetItem("羽織りもの・カーディガン", PackingCategory.CLOTHING, 1),
                PackingPresetItem("歩きやすい靴・サンダル", PackingCategory.CLOTHING, 1)
            )
        )
    )

    val starterPrepTasks: List<PrepTaskPreset> = listOf(
        PrepTaskPreset("交通手段（新幹線・航空券）を予約する", PrepTiming.MONTH_BEFORE),
        PrepTaskPreset("宿泊先の予約とチェックイン時間を確認する", PrepTiming.MONTH_BEFORE),
        PrepTaskPreset("現地の天気予報と服装をチェックする", PrepTiming.WEEK_BEFORE),
        PrepTaskPreset("行きたいお店や観光スポットの営業時間を確認", PrepTiming.WEEK_BEFORE),
        PrepTaskPreset("スマホ・モバイルバッテリー・カメラを満充電", PrepTiming.DAY_BEFORE),
        PrepTaskPreset("冷蔵庫の整理・ゴミ出し・戸締まり確認", PrepTiming.DEPARTURE_DAY)
    )
}
