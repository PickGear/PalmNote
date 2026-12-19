package com.palmnote.domain.util

import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.CurrencyMeta
import java.math.BigDecimal

/**
 * 记账页「金额三层口径」唯一计算入口（纯函数，可单测）。
 *
 * 输入是表单原始文本 + 当前钱包/汇率表 + 账单日，输出保存所需的原币 / 账户 / 本位币金额
 * 与汇率快照。缺汇率时返回 [BillMoneyResult.missingRateFrom]/[BillMoneyResult.missingRateTo]，
 * 由调用方阻断保存并提示补汇率，绝不按 1:1 兜底。
 */
object BillMoneyCalculator {

    data class BillMoneyResult(
        val billCurrency: String,
        val walletCurrency: String,
        val baseCurrency: String,
        val toWalletCurrency: String? = null,
        val amountMinor: Long? = null,
        val walletAmountMinor: Long? = null,
        val toWalletAmountMinor: Long? = null,
        val baseAmountMinor: Long? = null,
        val rateToWallet: String? = null,
        val rateWalletToBase: String? = null,
        val rateDate: Long? = null,
        val rateSource: String = ExchangeRate.SOURCE_LEGACY,
        val missingRateFrom: String? = null,
        val missingRateTo: String? = null
    )

    private data class RateLookup(val rate: BigDecimal, val effectiveOn: Long, val source: String)

    @Suppress("CyclomaticComplexMethod", "LongParameterList", "LongMethod")
    fun compute(
        type: BillType,
        amountRaw: String,
        formCurrency: String,
        walletCurrency: String,
        baseCurrency: String,
        toWalletCurrency: String?,
        rateToWalletInput: String,
        toWalletAmountInput: String,
        rates: List<ExchangeRate>,
        day: Long
    ): BillMoneyResult {
        val walletCode = CurrencyMeta.ofOrNull(walletCurrency)?.code ?: CurrencyMeta.DEFAULT_BASE_CURRENCY
        val baseCode = CurrencyMeta.ofOrNull(baseCurrency)?.code ?: CurrencyMeta.DEFAULT_BASE_CURRENCY
        val billCode = if (type == BillType.TRANSFER) {
            walletCode
        } else {
            CurrencyMeta.ofOrNull(formCurrency)?.code ?: walletCode
        }
        val billMeta = CurrencyMeta.of(billCode)
        val walletMeta = CurrencyMeta.of(walletCode)
        val baseMeta = CurrencyMeta.of(baseCode)
        val amountMinor = billMeta.parseMinor(amountRaw)

        fun lookup(code: String): RateLookup? {
            if (code == baseCode) return RateLookup(BigDecimal.ONE, day, ExchangeRate.SOURCE_LEGACY)
            val info = ExchangeRateResolver.resolveCross(rates, code, baseCode, day) ?: return null
            return RateLookup(info.rate, info.effectiveOn, info.source)
        }

        fun cross(from: String, to: String): Pair<BigDecimal?, RateLookup?> {
            if (from == to) return BigDecimal.ONE to RateLookup(BigDecimal.ONE, day, ExchangeRate.SOURCE_LEGACY)
            val info = ExchangeRateResolver.resolveCross(rates, from, to, day) ?: return null to null
            return info.rate to RateLookup(info.rate, info.effectiveOn, info.source)
        }

        val manualRate = CurrencyConverter.parseRate(rateToWalletInput)
        val toWalletCode = if (type == BillType.TRANSFER) {
            CurrencyMeta.ofOrNull(toWalletCurrency ?: walletCode)?.code ?: walletCode
        } else {
            null
        }
        val toMeta = toWalletCode?.let { CurrencyMeta.of(it) }

        // 1) 原币 → 账户扣款
        var rateToWallet: BigDecimal? = null
        var rateToWalletSource = ExchangeRate.SOURCE_LEGACY
        var rateToWalletDay = day
        var missingFrom: String? = null
        var missingTo: String? = null
        if (billCode == walletCode) {
            rateToWallet = BigDecimal.ONE
        } else if (manualRate != null) {
            rateToWallet = manualRate
            rateToWalletSource = ExchangeRate.SOURCE_MANUAL
        } else {
            val (auto, used) = cross(billCode, walletCode)
            if (auto == null) {
                missingFrom = if (lookup(billCode) == null) billCode else walletCode
                missingTo = if (missingFrom == billCode) walletCode else billCode
            } else {
                rateToWallet = auto
                rateToWalletSource = used?.source ?: ExchangeRate.SOURCE_LEGACY
                rateToWalletDay = used?.effectiveOn ?: day
            }
        }
        val walletAmount = when {
            amountMinor == null -> null
            type == BillType.TRANSFER -> amountMinor
            billCode == walletCode -> amountMinor
            rateToWallet != null -> CurrencyConverter.convertMinor(amountMinor, billMeta, walletMeta, rateToWallet)
            else -> null
        }

        // 2) 转账到账侧
        var toWalletAmount: Long? = null
        var missingToSide = false
        if (type == BillType.TRANSFER && toMeta != null) {
            val manualTo = toMeta.parseMinor(toWalletAmountInput)
            toWalletAmount = when {
                toMeta.code == billCode -> amountMinor
                manualTo != null -> manualTo
                amountMinor == null -> null
                else -> {
                    val (crossRate, _) = cross(billCode, toMeta.code)
                    if (crossRate == null) {
                        missingToSide = true
                        null
                    } else {
                        CurrencyConverter.convertMinor(amountMinor, billMeta, toMeta, crossRate)
                    }
                }
            }
        }

        // 3) 账户币种 → 本位币
        val walletToBaseLookup = if (walletCode == baseCode) {
            RateLookup(BigDecimal.ONE, day, ExchangeRate.SOURCE_LEGACY)
        } else {
            lookup(walletCode)
        }
        var missingBase = false
        val baseAmount = when {
            walletAmount == null -> null
            walletToBaseLookup != null ->
                CurrencyConverter.convertMinor(walletAmount, walletMeta, baseMeta, walletToBaseLookup.rate)
            type == BillType.TRANSFER -> 0L // 转账不进报表，缺本位币汇率不阻断转账
            else -> {
                missingBase = true
                null
            }
        }
        if (missingBase && missingFrom == null) {
            missingFrom = walletCode
            missingTo = baseCode
        }
        if (missingToSide && missingFrom == null) {
            missingFrom = billCode
            missingTo = toMeta?.code
        }

        val usedNonLegacy = rateToWalletSource != ExchangeRate.SOURCE_LEGACY
        val source = if (usedNonLegacy) {
            // 有手动输入则以 MANUAL 为准，否则取所用汇率记录来源
            rateToWalletSource
        } else if (walletToBaseLookup != null && walletCode != baseCode) {
            walletToBaseLookup.source
        } else if (missingFrom != null) {
            ExchangeRate.SOURCE_LEGACY
        } else {
            ExchangeRate.SOURCE_LEGACY
        }
        val rateDate = if (billCode == walletCode && walletCode == baseCode) {
            null
        } else if (type == BillType.TRANSFER && missingBase && usedNonLegacy) {
            rateToWalletDay
        } else {
            maxOf(rateToWalletDay, walletToBaseLookup?.effectiveOn ?: day)
        }

        return BillMoneyResult(
            billCurrency = billCode,
            walletCurrency = walletCode,
            baseCurrency = baseCode,
            toWalletCurrency = toMeta?.code,
            amountMinor = amountMinor,
            walletAmountMinor = walletAmount,
            toWalletAmountMinor = toWalletAmount,
            baseAmountMinor = baseAmount,
            rateToWallet = rateToWallet?.stripTrailingZeros()?.toPlainString(),
            rateWalletToBase = walletToBaseLookup?.rate?.stripTrailingZeros()?.toPlainString(),
            rateDate = rateDate,
            rateSource = source,
            missingRateFrom = missingFrom,
            missingRateTo = missingTo
        )
    }
}
