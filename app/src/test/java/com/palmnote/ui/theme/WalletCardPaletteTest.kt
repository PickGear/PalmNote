package com.palmnote.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test

class WalletCardPaletteTest {

    @Test
    fun `现有账户颜色按色相映射到对应彩底档`() {
        assertEquals(WalletCardPalette.Green, WalletCardPalette.toneFor("#07C160"))
        assertEquals(WalletCardPalette.Green, WalletCardPalette.toneFor("#4CAF50"))
        assertEquals(WalletCardPalette.Blue, WalletCardPalette.toneFor("#1677FF"))
        assertEquals(WalletCardPalette.Amber, WalletCardPalette.toneFor("#FF9800"))
        assertEquals(WalletCardPalette.Indigo, WalletCardPalette.toneFor("#9C27B0"))
        assertEquals(WalletCardPalette.Red, WalletCardPalette.toneFor("#F44336"))
        assertEquals(WalletCardPalette.Credit, WalletCardPalette.toneFor("#9E9E9E"))
    }

    @Test
    fun `非法颜色回退绿色档`() {
        assertEquals(WalletCardPalette.Green, WalletCardPalette.toneFor("not-a-color"))
        assertEquals(WalletCardPalette.Green, WalletCardPalette.toneFor(""))
    }

    @Test
    fun `彩底色值与 v2 设计稿一致`() {
        assertEquals(listOf(0xFF2FCB7B, 0xFF17955D, 0xFF0F7550), WalletCardPalette.Green.rgbList())
        assertEquals(listOf(0xFFF26A5A, 0xFFD6453C, 0xFFA62924), WalletCardPalette.Red.rgbList())
        assertEquals(listOf(0xFF4C9BFF, 0xFF2A72EB, 0xFF1B4FBF), WalletCardPalette.Blue.rgbList())
        assertEquals(listOf(0xFFF4BC4F, 0xFFDE9524, 0xFFB06F12), WalletCardPalette.Amber.rgbList())
        assertEquals(listOf(0xFF7C7CF5, 0xFF5652E0, 0xFF3B36B8), WalletCardPalette.Indigo.rgbList())
        assertEquals(listOf(0xFF71879C, 0xFF4A5D70, 0xFF33414F), WalletCardPalette.Credit.rgbList())
    }

    private fun WalletCardPalette.Tone.rgbList(): List<Long> = listOf(start, mid, end).map { it.toArgb().toLong() and 0xFFFFFFFFL }
}
