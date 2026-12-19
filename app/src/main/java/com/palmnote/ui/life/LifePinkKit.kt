package com.palmnote.ui.life

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.palmnote.ui.theme.ThemePackages

/** 生日 v2 粉稿的**共享基建**：页面渐变底 + 系统栏适配 + 浅色定妆。编辑页与详情页共用，口径只有一份。 */

/** 粉稿渐变的两端：顶 #FDF0F3（接状态栏）/ 底 #FCE0EA（接导航栏与窗口背景兜底）。 */
internal const val LIFE_PINK_TOP = 0xFFFDF0F3
internal const val LIFE_PINK_BOTTOM = 0xFFFCE0EA

internal fun lifePinkColors(): List<Color> = listOf(Color(LIFE_PINK_TOP), Color(LIFE_PINK_BOTTOM))

/** 生日模板识别（编辑/详情/卡片三处共用的同一判据）。 */
internal fun isPinkTemplate(templateIcon: String?): Boolean = templateIcon == "cake"

/**
 * 粉稿页面的浅色定妆：设计稿粉底为浅色专属，深色主题下白卡×浅字不可读，
 * 故整页压成浅色 scheme（以模板粉为主色）。非粉稿模板原样返回环境 scheme。
 */
@Composable
internal fun PinkPageTheme(pink: Boolean, accent: Color?, content: @Composable () -> Unit) {
    val pageScheme = if (pink && accent != null) {
        ThemePackages.lightScheme(accent)
    } else {
        MaterialTheme.colorScheme
    }
    MaterialTheme(colorScheme = pageScheme, content = content)
}

/**
 * 粉稿的系统栏适配（编辑页/详情页共用）：
 *
 * - `statusBarColor` 老系统仍生效；**Android 15+ 已忽略 `navigationBarColor`**
 *   （HyperOS/Android 16 真机实测：染色 API 无效，导航栏区域露出窗口背景 = 白），
 *   所以再把**窗口背景本身**染成渐变终点色兜底——窗口背景永远画在系统栏后面。
 * - 粉底为浅色，图标强制深色（深色主题里全局是白图标，不压会看不见）。
 * - [ambientDark] 必须用**定妆之前**的环境 scheme 算（在 [PinkPageTheme] 外层取），
 *   否则离开粉稿页时会把图标恢复成浅色定妆里的深色——深色主题下深底深字。
 * - **引用计数**：详情→编辑双向都是粉稿，导航转场期间两屏共存、后离场的一方
 *   dispose 时会把系统栏恢复成透明白底，覆盖仍在前台的粉稿屏——所以只有
 *   **最后一个离场者**（计数归零）才恢复基线；先入场的状态原样保留。
 */
private var pinkDepth = 0
private var pinkOrigBackground: android.graphics.drawable.Drawable? = null

@Composable
internal fun LifePinkSystemBarsEffect(enabled: Boolean, ambientDark: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled, ambientDark) {
        val w = (view.context as? Activity)?.window
        val controller = w?.let { WindowCompat.getInsetsController(it, view) }
        if (enabled) {
            pinkDepth += 1
            if (pinkDepth == 1) pinkOrigBackground = w?.decorView?.background
            w?.statusBarColor = LIFE_PINK_TOP.toAndroidColor()
            w?.navigationBarColor = LIFE_PINK_BOTTOM.toAndroidColor()
            w?.decorView?.background = ColorDrawable(LIFE_PINK_BOTTOM.toAndroidColor())
            controller?.isAppearanceLightStatusBars = true
            controller?.isAppearanceLightNavigationBars = true
        }
        onDispose {
            if (enabled) {
                pinkDepth -= 1
                if (pinkDepth == 0) {
                    controller?.isAppearanceLightStatusBars = !ambientDark
                    controller?.isAppearanceLightNavigationBars = !ambientDark
                    w?.apply {
                        statusBarColor = android.graphics.Color.TRANSPARENT
                        navigationBarColor = android.graphics.Color.TRANSPARENT
                        decorView.background = pinkOrigBackground
                    }
                    pinkOrigBackground = null
                }
            }
        }
    }
}

/** Compose ARGB Long → android 图形色。 */
private fun Long.toAndroidColor(): Int = this.toInt()

/**
 * 分类 / 状态浅底的**唯一**混合比例。
 *
 * 此前全模块并存 0.82 / 0.85 / 0.86 / 0.88 / 0.90 五种比例——同一语义在不同组件里
 * 深浅不一，拼接感强，是「生活模块像另一套组件」的隐性来源。改比例只改这里。
 */
internal const val LIFE_TINT_MIX = 0.90f

/**
 * 分类色 → 同档浅底（图标圆底 / 浅色块 / 胶囊统一走这里；取当前主题 surface，暗色自动变深）。
 *
 * **不要**用它算数据可视化色阶：心情热力图 / 心情条故意更饱和（0.80～0.82），
 * 那是「强弱编码」而不是装饰底，混进同档会削弱区分度。
 */
@Composable
internal fun lifeTint(base: Color): Color =
    lerp(base, MaterialTheme.colorScheme.surface, LIFE_TINT_MIX)
