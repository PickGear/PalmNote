package com.palmnote.domain.model

/**
 * 应用支持的 ISO 币种静态元数据（离线，不随汇率更新变化）。
 *
 * - [decimals] 是币种最小单位小数位：JPY/KRW 0 位、KWD/BHD 3 位、其余 2 位；
 *   所有金额入库均为该币种最小单位整数（CNY 的「分」、JPY 的「円」、KWD 的「fils」）。
 * - [symbol] 用于紧凑展示，[code] 永远同时可读，避免 CNY/JPY 都显示「¥」造成歧义。
 */
data class CurrencyMeta(
    val code: String,
    val symbol: String,
    val decimals: Int,
    val nameZh: String,
    val nameEn: String
) {
    /** 1 个主单位 = 10^decimals 个最小单位。 */
    val minorUnitScale: Long
        get() {
            var result = 1L
            repeat(decimals) { result *= 10L }
            return result
        }

    /** 解析用户输入的主单位金额字符串（可含千分位逗号）到该币种最小单位整数；非法返回 null。 */
    fun parseMinor(raw: String): Long? {
        val cleaned = raw.replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            java.math.BigDecimal(cleaned)
                .movePointRight(decimals)
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    /** 最小单位整数 → 主单位显式小数位字符串（不含符号/分组，供输入框与导出使用）。 */
    fun toPlainString(minor: Long): String =
        java.math.BigDecimal.valueOf(minor)
            .movePointLeft(decimals)
            .setScale(decimals)
            .toPlainString()

    companion object {
        val CNY = CurrencyMeta("CNY", "¥", 2, "人民币", "Chinese Yuan")
        val USD = CurrencyMeta("USD", "US$", 2, "美元", "US Dollar")
        val EUR = CurrencyMeta("EUR", "€", 2, "欧元", "Euro")
        val JPY = CurrencyMeta("JPY", "JP¥", 0, "日元", "Japanese Yen")
        val HKD = CurrencyMeta("HKD", "HK$", 2, "港币", "Hong Kong Dollar")
        val GBP = CurrencyMeta("GBP", "£", 2, "英镑", "British Pound")
        val KRW = CurrencyMeta("KRW", "₩", 0, "韩元", "South Korean Won")
        val TWD = CurrencyMeta("TWD", "NT$", 2, "新台币", "New Taiwan Dollar")
        val SGD = CurrencyMeta("SGD", "S$", 2, "新加坡元", "Singapore Dollar")
        val AUD = CurrencyMeta("AUD", "A$", 2, "澳元", "Australian Dollar")
        val CAD = CurrencyMeta("CAD", "C$", 2, "加拿大元", "Canadian Dollar")
        val CHF = CurrencyMeta("CHF", "Fr", 2, "瑞士法郎", "Swiss Franc")
        val THB = CurrencyMeta("THB", "฿", 2, "泰铢", "Thai Baht")
        val MYR = CurrencyMeta("MYR", "RM", 2, "马来西亚林吉特", "Malaysian Ringgit")
        val PHP = CurrencyMeta("PHP", "₱", 2, "菲律宾比索", "Philippine Peso")
        val VND = CurrencyMeta("VND", "₫", 0, "越南盾", "Vietnamese Dong")
        val IDR = CurrencyMeta("IDR", "Rp", 2, "印尼盾", "Indonesian Rupiah")
        val INR = CurrencyMeta("INR", "₹", 2, "印度卢比", "Indian Rupee")
        val KWD = CurrencyMeta("KWD", "KD", 3, "科威特第纳尔", "Kuwaiti Dinar")
        val BHD = CurrencyMeta("BHD", "BD", 3, "巴林第纳尔", "Bahraini Dinar")
        val AED = CurrencyMeta("AED", "د.إ", 2, "阿联酋迪拉姆", "UAE Dirham")
        val SAR = CurrencyMeta("SAR", "﷼", 2, "沙特里亚尔", "Saudi Riyal")
        val RUB = CurrencyMeta("RUB", "₽", 2, "俄罗斯卢布", "Russian Ruble")
        val TRY = CurrencyMeta("TRY", "₺", 2, "土耳其里拉", "Turkish Lira")
        val BRL = CurrencyMeta("BRL", "R$", 2, "巴西雷亚尔", "Brazilian Real")
        val MXN = CurrencyMeta("MXN", "MX$", 2, "墨西哥比索", "Mexican Peso")
        val ZAR = CurrencyMeta("ZAR", "R", 2, "南非兰特", "South African Rand")
        val NZD = CurrencyMeta("NZD", "NZ$", 2, "新西兰元", "New Zealand Dollar")

        val supported: List<CurrencyMeta> = listOf(
            CNY, USD, EUR, JPY, HKD, GBP, KRW, TWD, SGD, AUD, CAD, CHF,
            THB, MYR, PHP, VND, IDR, INR, KWD, BHD, AED, SAR, RUB, TRY,
            BRL, MXN, ZAR, NZD
        )

        private val byCode: Map<String, CurrencyMeta> = supported.associateBy { it.code }

        /** 已知币种查表；未知代码抛出，绝不静默按 CNY 处理。 */
        fun of(code: String): CurrencyMeta =
            byCode[code.uppercase()] ?: error("Unsupported currency: $code")

        fun ofOrNull(code: String): CurrencyMeta? = byCode[code.uppercase()]

        val DEFAULT_BASE_CURRENCY = CNY.code
    }
}
