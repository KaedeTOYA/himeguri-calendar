package app.himeguri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.himeguri.MainActivity
import app.himeguri.data.AppRepository
import app.himeguri.data.Tag
import app.himeguri.ui.highlightColor
import app.himeguri.ui.onHighlightColor
import app.himeguri.ui.onTagColor
import app.himeguri.ui.tagColor
import java.time.DayOfWeek
import java.time.LocalDate

/** 今週（日曜始まり）を1行で表示するウィジェット。 */
class WeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        AppRepository.init(context)
        AppRepository.refreshToday()
        provideContent {
            GlanceTheme {
                WeekContent()
            }
        }
    }
}

private fun startOfWeek(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value % 7).toLong())

private val SUNDAY_COLOR = ColorProvider(day = Color(0xFFD32F2F), night = Color(0xFFEF9A9A))
private val SATURDAY_COLOR = ColorProvider(day = Color(0xFF1976D2), night = Color(0xFF90CAF9))

// 区切り線：背景に対して控えめな半透明色
private val SEPARATOR_COLOR = ColorProvider(day = Color(0x24000000), night = Color(0x33FFFFFF))

private val WEEKDAYS = listOf("日", "月", "火", "水", "木", "金", "土")

private val NUMBER_HEIGHT = 16.dp
private val TAG_HEIGHT = 13.dp

@Composable
private fun WeekContent() {
    val data by AppRepository.data.collectAsState()
    val today by AppRepository.today.collectAsState()
    val size = LocalSize.current
    val start = startOfWeek(today)
    val visibleTags = data.tags.filter { it.visible }
    // 外側の余白・日付の高さを除いて入るタグの行数
    val maxLines = ((size.height - 8.dp - NUMBER_HEIGHT) / TAG_HEIGHT).toInt().coerceIn(1, 8)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(4.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        for (i in 0 until 7) {
            val date = start.plusDays(i.toLong())
            val tags = data.tagsOn(date, visibleTags)
            DayColumn(
                date = date,
                isToday = date == today,
                tags = tags,
                maxLines = maxLines,
                showSeparator = i > 0,
                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun DayColumn(
    date: LocalDate,
    isToday: Boolean,
    tags: List<Tag>,
    maxLines: Int,
    showSeparator: Boolean,
    modifier: GlanceModifier,
) {
    val colors = GlanceTheme.colors
    // Glance の Row は子要素10個までなので、区切り線は各日の列の中（左端）に置く
    Row(modifier = modifier) {
    if (showSeparator) {
        Box(
            GlanceModifier
                .width(1.dp)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
        ) {
            Box(GlanceModifier.fillMaxSize().background(SEPARATOR_COLOR)) {}
        }
    }
    Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 1.dp)) {
        var inner = GlanceModifier.fillMaxSize().cornerRadius(6.dp).padding(horizontal = 2.dp, vertical = 1.dp)
        // ウィジェットは前回の表示を使い回すので、今日でない日も必ず背景を指定する（透明）
        inner = inner.background(
            if (isToday) ColorProvider(day = highlightColor(false), night = highlightColor(true))
            else ColorProvider(Color.Transparent)
        )
        Column(modifier = inner) {
            val label = if (date.dayOfMonth == 1) "${date.monthValue}/1" else date.dayOfMonth.toString()
            val numberColor = when {
                isToday -> ColorProvider(day = onHighlightColor(false), night = onHighlightColor(true))
                date.dayOfWeek == DayOfWeek.SUNDAY -> SUNDAY_COLOR
                date.dayOfWeek == DayOfWeek.SATURDAY -> SATURDAY_COLOR
                else -> colors.onSurface
            }
            Text(
                text = "$label(${WEEKDAYS[date.dayOfWeek.value % 7]})",
                maxLines = 1,
                modifier = GlanceModifier.height(NUMBER_HEIGHT),
                style = TextStyle(
                    color = numberColor,
                    fontSize = 11.sp,
                    fontWeight = if (isToday || date.dayOfMonth == 1) FontWeight.Bold else FontWeight.Normal,
                ),
            )
            val overflow = tags.size > maxLines
            val shown = if (overflow) tags.take(maxLines - 1) else tags
            shown.forEach { TagLabel(it) }
            if (overflow) {
                Text(
                    text = "+${tags.size - shown.size}",
                    maxLines = 1,
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 9.sp),
                )
            }
        }
    }
    }
}

@Composable
private fun TagLabel(tag: Tag) {
    val c = tagColor(tag.color)
    Column(GlanceModifier.fillMaxWidth()) {
        Spacer(GlanceModifier.height(1.dp))
        Text(
            text = tag.name,
            maxLines = 1,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(TAG_HEIGHT - 1.dp)
                .background(c)
                .cornerRadius(3.dp)
                .padding(horizontal = 2.dp),
            style = TextStyle(color = ColorProvider(onTagColor(c)), fontSize = 9.sp),
        )
    }
}
