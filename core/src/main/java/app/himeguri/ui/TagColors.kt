package app.himeguri.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** タグに使える色（タグには index で保存する） */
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
