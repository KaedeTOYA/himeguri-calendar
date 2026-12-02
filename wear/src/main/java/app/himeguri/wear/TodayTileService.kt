package app.himeguri.wear

import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import app.himeguri.data.Tag
import app.himeguri.ui.onTagColor
import app.himeguri.ui.tagColor
import androidx.compose.ui.graphics.toArgb
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** 文字盤から横にスワイプすると出るタイル：今日のタグを表示し、タップで付け外しする */
class TodayTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** タグボタンの寸法（dp / sp）。rowHeight は行間込み */
    private data class Sizes(val fontSp: Float, val paddingH: Float, val paddingV: Float, val rowHeight: Float)
    private var sizes = Sizes(fontSp = 13f, paddingH = 8f, paddingV = 5f, rowHeight = 30f)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val future = ResolvableFuture.create<TileBuilders.Tile>()
        val today = LocalDate.now()
        val device = requestParams.deviceConfiguration
        val clicked = requestParams.currentState.lastClickableId
        scope.launch {
            var message: String? = null
            // タグのタップ：今日の付け外しをしてスマホに伝える（同じタップは二度処理しない）
            val toggle = parseToggleId(clicked)
            if (toggle != null && clicked != lastHandledClick()) {
                setLastHandledClick(clicked)
                val before = WatchStore.load(this@TodayTileService)
                if (before != null) {
                    if (WatchStore.sendToggle(this@TodayTileService, today.toEpochDay(), toggle)) {
                        WatchStore.save(this@TodayTileService, before.toggle(today, toggle), updateTile = false)
                    } else {
                        message = "スマホ未接続"
                    }
                }
            }
            val timeline = TimelineBuilders.Timeline.fromLayoutElement(layout(today, device, message))
            if (message != null) {
                // メッセージは数秒後に描き直して消す
                val appContext = applicationContext
                CoroutineScope(Dispatchers.Default).launch {
                    delay(4_000L)
                    getUpdater(appContext).requestUpdate(TodayTileService::class.java)
                }
            }
            val tile = TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                // 日付が変わったら描き直してもらう
                .setFreshnessIntervalMillis(millisUntilTomorrow(today))
                .setTileTimeline(timeline)
                .build()
            future.set(tile)
        }
        return future
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    // ---- タップの重複防止：クリックIDに描画ごとの番号を入れ、処理済みのIDを覚えておく ----

    private val prefs by lazy { getSharedPreferences("tile", MODE_PRIVATE) }
    private fun lastHandledClick(): String? = prefs.getString("handled", null)
    // すぐにプロセスが終わることがあるので、書き込み完了を待つ（commit）
    private fun setLastHandledClick(id: String) = prefs.edit().putString("handled", id).commit()
    private fun nextRenderId(): Long {
        val n = prefs.getLong("render", 0L) + 1
        prefs.edit().putLong("render", n).commit()
        return n
    }

    /** "toggle:<tagId>:<renderId>" → tagId */
    private fun parseToggleId(id: String): Long? {
        val parts = id.split(":")
        if (parts.size != 3 || parts[0] != "toggle") return null
        return parts[1].toLongOrNull()
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> =
        ResolvableFuture.create<ResourceBuilders.Resources>().apply {
            set(ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build())
        }

    private fun layout(today: LocalDate, device: DeviceParameters, message: String?): LayoutElementBuilders.LayoutElement {
        val data = WatchStore.load(this)
        val tags = data?.tags?.filter { it.visible }
        val renderId = nextRenderId()

        // アプリを開く（日付・「ほか◯件」のタップ）
        val openApp = ModifiersBuilders.Clickable.Builder()
            .setId("open")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(
                        ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(packageName)
                            .setClassName(MainActivity::class.java.name)
                            .build()
                    )
                    .build()
            )
            .build()

        // 小さい画面（Pixel Watch など）では少し詰める
        sizes = if (device.screenWidthDp < 210) Sizes(fontSp = 12f, paddingH = 6f, paddingV = 4f, rowHeight = 27f)
        else Sizes(fontSp = 13f, paddingH = 8f, paddingV = 5f, rowHeight = 30f)

        val wd = WEEKDAYS[today.dayOfWeek.value % 7]
        val content = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Box.Builder()
                    .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(openApp).build())
                    .addContent(
                        Text.Builder(this, "${today.monthValue}/${today.dayOfMonth}（$wd）")
                            .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                            .setColor(argb(0xFFFFFFFF.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(vSpace(8f))

        when {
            tags == null -> content.addContent(caption("スマホでひめぐりを開いてください", clickable = openApp))
            tags.isEmpty() -> content.addContent(caption("表示中のタグがありません", clickable = openApp))
            else -> {
                // タグ名の長さから幅を見積もり、1行に入るだけ並べて折り返す
                val maxRowWidth = device.screenWidthDp * ROW_WIDTH_RATIO
                val rows = packRows(tags, maxRowWidth)
                // 入る行数は画面の高さから決める（丸い画面の上下は狭いので控えめに）
                val maxRows = ((device.screenHeightDp * 0.74f - 28f) / sizes.rowHeight).toInt().coerceIn(2, 5)
                val shownRows = rows.take(maxRows).map { it.toMutableList() }
                var hidden = rows.drop(maxRows).sumOf { it.size }
                // 入りきらないときは最後の行に「ほか◯件」ボタンを置く（場所が無ければタグを減らす）
                if (hidden > 0) {
                    val last = shownRows.last()
                    fun rowWidth() = last.sumOf { chipWidth(it.name).toDouble() }.toFloat() + CHIP_GAP * last.size
                    while (last.size > 1 && rowWidth() + chipWidth("ほか${hidden + 1}件") > maxRowWidth) {
                        last.removeAt(last.lastIndex)
                        hidden++
                    }
                }
                shownRows.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0) content.addContent(vSpace(4f))
                    val r = LayoutElementBuilders.Row.Builder()
                    row.forEachIndexed { i, tag ->
                        if (i > 0) r.addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(CHIP_GAP)).build())
                        r.addContent(tagLabel(tag, on = data.isTagOn(tag, today), clickId = "toggle:${tag.id}:$renderId"))
                    }
                    if (hidden > 0 && rowIndex == shownRows.lastIndex) {
                        r.addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(CHIP_GAP)).build())
                        r.addContent(chip("ほか${hidden}件", fill = 0xFFFFFFFF.toInt(), border = null, textColor = 0xFF000000.toInt(), clickable = openApp))
                    }
                    content.addContent(r.build())
                }
            }
        }
        if (message != null) {
            content.addContent(vSpace(4f))
            // 丸い画面の端で切れないよう幅を抑えて折り返す
            content.addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(dp(device.screenWidthDp * 0.7f))
                    .addContent(caption(message, error = true))
                    .build()
            )
        }

        // 丸い画面の真ん中に置く
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(content.build())
            .build()
    }

    /** 1行に入るだけタグを詰めて行に分ける */
    private fun packRows(tags: List<Tag>, maxWidth: Float): List<List<Tag>> {
        val rows = mutableListOf<MutableList<Tag>>()
        var width = 0f
        for (tag in tags) {
            val w = chipWidth(tag.name)
            val current = rows.lastOrNull()
            if (current == null || width + CHIP_GAP + w > maxWidth) {
                rows.add(mutableListOf(tag))
                width = w
            } else {
                current.add(tag)
                width += CHIP_GAP + w
            }
        }
        return rows
    }

    /** タグボタンの幅の見積もり（dp）：全角は文字の大きさ、半角はその6割 */
    private fun chipWidth(name: String): Float {
        val text = name.sumOf { ch -> if (ch.code < 0x2E80) 0.6 else 1.0 }.toFloat() * sizes.fontSp
        return text + sizes.paddingH * 2 + 3f
    }

    private fun vSpace(h: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(dp(h)).build()

    /** タグのボタン。付いていればタグの色で塗り、付いていなければ輪郭だけ。タップで付け外し */
    private fun tagLabel(tag: Tag, on: Boolean, clickId: String): LayoutElementBuilders.LayoutElement {
        val c = tagColor(tag.color).toArgb()
        val toggle = ModifiersBuilders.Clickable.Builder()
            .setId(clickId)
            .setOnClick(ActionBuilders.LoadAction.Builder().build())
            .build()
        return if (on) chip(tag.name, fill = c, border = null, textColor = onTagColor(tagColor(tag.color)).toArgb(), clickable = toggle)
        else chip(tag.name, fill = 0x00000000, border = c, textColor = 0xFFE0E0E0.toInt(), clickable = toggle)
    }

    /** 角丸のボタン */
    private fun chip(
        text: String,
        fill: Int,
        border: Int?,
        textColor: Int,
        clickable: ModifiersBuilders.Clickable,
    ): LayoutElementBuilders.LayoutElement {
        val modifiers = ModifiersBuilders.Modifiers.Builder()
            .setBackground(
                ModifiersBuilders.Background.Builder()
                    .setColor(argb(fill))
                    .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(12f)).build())
                    .build()
            )
            .setPadding(
                ModifiersBuilders.Padding.Builder()
                    .setStart(dp(sizes.paddingH)).setEnd(dp(sizes.paddingH))
                    .setTop(dp(sizes.paddingV)).setBottom(dp(sizes.paddingV))
                    .build()
            )
            .setClickable(clickable)
        if (border != null) {
            modifiers.setBorder(ModifiersBuilders.Border.Builder().setWidth(dp(1.5f)).setColor(argb(border)).build())
        }
        return LayoutElementBuilders.Box.Builder()
            .setWidth(wrap())
            .setHeight(wrap())
            .setModifiers(modifiers.build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(text)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(sizes.fontSp))
                            .setColor(argb(textColor))
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun caption(
        text: String,
        error: Boolean = false,
        clickable: ModifiersBuilders.Clickable? = null,
    ): LayoutElementBuilders.LayoutElement {
        val t = Text.Builder(this, text)
            .setTypography(Typography.TYPOGRAPHY_CAPTION2)
            .setColor(argb(if (error) 0xFFFF8A80.toInt() else 0xFFBDBDBD.toInt()))
            .setMaxLines(2)
            .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
            .build()
        if (clickable == null) return t
        return LayoutElementBuilders.Box.Builder()
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(clickable).build())
            .addContent(t)
            .build()
    }

    private fun millisUntilTomorrow(today: LocalDate): Long {
        val next = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return (next - System.currentTimeMillis()).coerceAtLeast(60_000L) + 1_000L
    }

    private companion object {
        const val RESOURCES_VERSION = "1"
        const val ROW_WIDTH_RATIO = 0.82f // 丸い画面でも端が切れない幅
        const val CHIP_GAP = 4f
        val WEEKDAYS = listOf("日", "月", "火", "水", "木", "金", "土")
    }
}
