package com.palmnote.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 账户卡彩底渐变映射（按账户颜色分 6 档）：
 * 绿 / 红 / 蓝 / 琥珀 / 靛 / 蓝灰。有自定义背景图时仍优先用图，不走这里。
 * 色值按 ui-polish-20261216-v2 设计稿；颜色由 `Wallet.color` 的色相与饱和度分档。
 */
object WalletCardPalette {
    data class Tone(val start: Color, val mid: Color, val end: Color)

    val Green = Tone(Color(0xFF2FCB7B), Color(0xFF17955D), Color(0xFF0F7550))
    val Red = Tone(Color(0xFFF26A5A), Color(0xFFD6453C), Color(0xFFA62924))
    val Blue = Tone(Color(0xFF4C9BFF), Color(0xFF2A72EB), Color(0xFF1B4FBF))
    val Amber = Tone(Color(0xFFF4BC4F), Color(0xFFDE9524), Color(0xFFB06F12))
    val Indigo = Tone(Color(0xFF7C7CF5), Color(0xFF5652E0), Color(0xFF3B36B8))
    val Credit = Tone(Color(0xFF71879C), Color(0xFF4A5D70), Color(0xFF33414F))

    fun toneFor(colorHex: String): Tone {
        val rgb = parseHex(colorHex) ?: return Green
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val saturation = if (max == 0) 0f else delta.toFloat() / max
        if (delta == 0 || saturation < 0.18f) return Credit
        return classifyHue(hueOf(r, g, b, max, delta))
    }

    private fun hueOf(r: Int, g: Int, b: Int, max: Int, delta: Int): Float {
        val raw = when (max) {
            r -> 60f * (((g - b).toFloat() / delta) % 6f)
            else -> 60f * (
                if (max == g) (b - r).toFloat() / delta + 2f
                else (r - g).toFloat() / delta + 4f
                )
        }
        return if (raw < 0f) raw + 360f else raw
    }

    private fun classifyHue(hue: Float): Tone = when {
        hue < 15f || hue >= 330f -> Red
        hue < 65f -> Amber
        hue < 175f -> Green
        hue < 225f -> Blue
        else -> Indigo
    }

    fun gradient(colorHex: String): List<Color> {
        val tone = toneFor(colorHex)
        return listOf(tone.start, tone.mid, tone.end)
    }

    private fun parseHex(raw: String): Int? {
        val hex = raw.removePrefix("#")
        if (hex.length != 6) return null
        return hex.toIntOrNull(16)
    }
}
