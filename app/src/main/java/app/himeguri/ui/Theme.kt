package app.himeguri.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList

@Composable
fun HimeguriTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, typography = JapaneseTypography, content = content)
}

/**
 * 端末の言語が日本語以外でも、漢字を中国語の字形ではなく日本語の字形で表示するため、
 * すべての文字スタイルに ja-JP ロケールを指定する。
 */
private val JapaneseTypography: Typography = Typography().let { t ->
    val ja = LocaleList(Locale("ja-JP"))
    fun TextStyle.ja() = copy(localeList = ja)
    t.copy(
        displayLarge = t.displayLarge.ja(),
        displayMedium = t.displayMedium.ja(),
        displaySmall = t.displaySmall.ja(),
        headlineLarge = t.headlineLarge.ja(),
        headlineMedium = t.headlineMedium.ja(),
        headlineSmall = t.headlineSmall.ja(),
        titleLarge = t.titleLarge.ja(),
        titleMedium = t.titleMedium.ja(),
        titleSmall = t.titleSmall.ja(),
        bodyLarge = t.bodyLarge.ja(),
        bodyMedium = t.bodyMedium.ja(),
        bodySmall = t.bodySmall.ja(),
        labelLarge = t.labelLarge.ja(),
        labelMedium = t.labelMedium.ja(),
        labelSmall = t.labelSmall.ja(),
    )
}

val TagPalette = listOf(
    Color(0xFFE53935), // 赤
    Color(0xFFFB8C00), // オレンジ
    Color(0xFFFDD835), // 黄
    Color(0xFF7CB342), // 黄緑
    Color(0xFF43A047), // 緑
    Color(0xFF00897B), // 青緑
    Color(0xFF039BE5), // 水色
    Color(0xFF3949AB), // 藍
    Color(0xFF8E24AA), // 紫
    Color(0xFFD81B60), // ピンク
    Color(0xFF6D4C41), // 茶
    Color(0xFF757575), // グレー
)

fun tagColor(index: Int): Color = TagPalette[Math.floorMod(index, TagPalette.size)]

fun onTagColor(c: Color): Color = if (c.luminance() > 0.5f) Color.Black else Color.White
