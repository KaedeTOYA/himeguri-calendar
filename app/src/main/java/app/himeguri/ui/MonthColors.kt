package app.himeguri.ui

import androidx.compose.ui.graphics.Color

/**
 * 月ごとの色。色相環を1か月30°ずつ回し、12か月で一周する。
 * 冬=紫〜青、春=水色〜新緑、夏=黄緑〜オレンジ、秋=赤〜赤紫。
 */
fun monthHue(month: Int): Float = Math.floorMod(250 - (month - 1) * 30, 360).toFloat()

/** 日の枠の背景に使う薄い色 */
fun monthTint(month: Int, dark: Boolean): Color =
    if (dark) Color.hsl(monthHue(month), 0.20f, 0.14f)
    else Color.hsl(monthHue(month), 0.60f, 0.97f)

/** 今日のハイライト・選択枠の色（月・テーマに関係なく中くらいの灰色） */
@Suppress("UNUSED_PARAMETER")
fun highlightColor(dark: Boolean): Color = Color(0xFF8C8C8C)

/** ハイライト色の上に載せる文字色 */
@Suppress("UNUSED_PARAMETER")
fun onHighlightColor(dark: Boolean): Color = Color.Black
