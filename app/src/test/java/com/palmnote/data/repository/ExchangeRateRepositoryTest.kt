package com.palmnote.data.repository

import android.app.Application
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyConverter
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class ExchangeRateRepositoryTest {

    @Test
    fun `parseImport 支持 JSON 与 CSV 并忽略无效行`() {
        val json = ExchangeRateRepository.parseImport(
            """{"USD":"7.125","JPY":0.0478,"UNKNOWN":1,"EUR":"0"}""",
            defaultDay = 20000L
        )
        assertEquals(2, json.size)
        assertEquals("USD", json[0].currency)
        assertEquals("7.125", json[0].rate)
        assertEquals("JPY", json[1].currency)
        assertEquals("0.0478", json[1].rate)

        val csv = ExchangeRateRepository.parseImport(
            "currency,rate,effectiveOn\nUSD,7.10,2026-12-15\nEUR,7.76\nbad,1\n",
            defaultDay = 20000L
        )
        assertEquals(2, csv.size)
        assertEquals("USD", csv[0].currency)
        assertEquals("7.1", csv[0].rate)
        assertEquals("EUR", csv[1].currency)
        assertEquals(20000L, csv[1].effectiveOn)
    }

    @Test
    fun `接口返回 1 基准币等于 x 外币 时取倒数入库`() {
        // base=CNY，接口返回 USD=0.125 → 1 USD = 8 CNY
        assertEquals("8", ExchangeRateRepository.apiRateToBase("0.125"))
        // base=CNY，接口返回 JPY=20 → 1 JPY = 0.05 CNY
        assertEquals("0.05", ExchangeRateRepository.apiRateToBase("20"))
        assertNull(ExchangeRateRepository.apiRateToBase("0"))
        assertNull(ExchangeRateRepository.apiRateToBase(""))
    }

    @Test
    fun `parseImport 无有效汇率时报错`() {
        assertThrows(IOException::class.java) {
            ExchangeRateRepository.parseImport("USD,0\nEUR,-1\n", 20000L)
        }
    }

    @Test
    fun `最小单位换算按目标币种小数位 HALF_UP 一次舍入`() {
        // 100.00 CNY → USD (rate 0.14) = 14.00 USD → 1400 美分
        assertEquals(
            1400L,
            CurrencyConverter.convertMinor(10000L, CurrencyMeta.CNY, CurrencyMeta.USD, BigDecimal("0.14"))
        )
        // 100.00 CNY → JPY (0 位小数, rate 20.5) = 2050 円
        assertEquals(
            2050L,
            CurrencyConverter.convertMinor(10000L, CurrencyMeta.CNY, CurrencyMeta.JPY, BigDecimal("20.5"))
        )
        // 同币种不换算
        assertEquals(
            1234L,
            CurrencyConverter.convertMinor(1234L, CurrencyMeta.CNY, CurrencyMeta.CNY, BigDecimal("99"))
        )
        assertNull(CurrencyConverter.parseRate("0"))
        assertNull(CurrencyConverter.parseRate("abc"))
    }
}
