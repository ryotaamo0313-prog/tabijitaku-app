package com.example.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val nameJa: String,
    val defaultRateToJpy: Double,
    val decimalDigits: Int = 2
)

object TravelCurrencyUtils {
    val supportedCurrencies: List<CurrencyOption> = listOf(
        CurrencyOption("JPY", "¥", "日本円", 1.0, 0),
        CurrencyOption("USD", "$", "米ドル", 152.0, 2),
        CurrencyOption("EUR", "€", "ユーロ", 165.0, 2),
        CurrencyOption("KRW", "₩", "韓国ウォン", 0.11, 0),
        CurrencyOption("TWD", "NT$", "台湾ドル", 4.7, 0),
        CurrencyOption("THB", "฿", "タイバーツ", 4.4, 0),
        CurrencyOption("GBP", "£", "英ポンド", 195.0, 2),
        CurrencyOption("AUD", "A$", "豪ドル", 98.0, 2),
        CurrencyOption("SGD", "S$", "シンガポールドル", 114.0, 2),
        CurrencyOption("HKD", "HK$", "香港ドル", 19.5, 2),
        CurrencyOption("CAD", "C$", "カナダドル", 110.0, 2),
        CurrencyOption("CHF", "CHF", "スイスフラン", 173.0, 2),
        CurrencyOption("CNY", "CN¥", "中国人民元", 21.0, 2),
        CurrencyOption("VND", "₫", "ベトナムドン", 0.006, 0),
        CurrencyOption("PHP", "₱", "フィリピンペソ", 2.65, 0),
        CurrencyOption("NZD", "NZ$", "NZドル", 90.0, 2)
    )

    fun optionFor(code: String?): CurrencyOption =
        supportedCurrencies.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
            ?: supportedCurrencies.first()

    fun inferCurrencyForTimeZone(timeZoneId: String): CurrencyOption {
        val code = when (timeZoneId) {
            "Asia/Tokyo" -> "JPY"
            "Asia/Seoul" -> "KRW"
            "Asia/Taipei" -> "TWD"
            "Asia/Bangkok" -> "THB"
            "Asia/Singapore" -> "SGD"
            "Asia/Hong_Kong" -> "HKD"
            "Asia/Shanghai" -> "CNY"
            "Asia/Ho_Chi_Minh" -> "VND"
            "Asia/Manila" -> "PHP"
            "Pacific/Honolulu", "America/Los_Angeles", "America/New_York", "Pacific/Guam" -> "USD"
            "America/Vancouver", "America/Toronto" -> "CAD"
            "Europe/London" -> "GBP"
            "Europe/Paris", "Europe/Rome", "Europe/Berlin", "Europe/Madrid" -> "EUR"
            "Europe/Zurich" -> "CHF"
            "Australia/Sydney", "Australia/Melbourne" -> "AUD"
            "Pacific/Auckland" -> "NZD"
            else -> "JPY"
        }
        return optionFor(code)
    }

    fun convertToJpy(amount: Double, currencyCode: String, tripCurrencyCode: String, tripRateToJpy: Double): Long {
        if (amount <= 0.0) return 0L
        if (currencyCode.equals("JPY", ignoreCase = true)) {
            return amount.roundToLong()
        }
        val rate = if (currencyCode.equals(tripCurrencyCode, ignoreCase = true) && tripRateToJpy > 0.0) {
            tripRateToJpy
        } else {
            optionFor(currencyCode).defaultRateToJpy
        }
        return (amount * rate).roundToLong().coerceAtLeast(0L)
    }

    fun convertFromJpy(amountJpy: Long, rateToJpy: Double): Double {
        if (rateToJpy <= 0.0) return amountJpy.toDouble()
        return amountJpy.toDouble() / rateToJpy
    }

    fun formatJpy(amountJpy: Long): String {
        val nf = NumberFormat.getNumberInstance(Locale.JAPAN)
        return "¥${nf.format(amountJpy)}"
    }

    fun formatCurrency(amount: Double, currencyCode: String): String {
        val opt = optionFor(currencyCode)
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (opt.decimalDigits == 0 || amount % 1.0 == 0.0) 0 else opt.decimalDigits
            maximumFractionDigits = opt.decimalDigits
        }
        return "${opt.symbol}${nf.format(amount)}"
    }

    fun formatRateDescription(currencyCode: String, rateToJpy: Double): String {
        val formattedRate = if (rateToJpy < 1.0) {
            String.format(Locale.US, "%.4f", rateToJpy).trimEnd('0').trimEnd('.')
        } else {
            String.format(Locale.US, "%.2f", rateToJpy).trimEnd('0').trimEnd('.')
        }
        return "1 $currencyCode = ${formattedRate}円"
    }
}
