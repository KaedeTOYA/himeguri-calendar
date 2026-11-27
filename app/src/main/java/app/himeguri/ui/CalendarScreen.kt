package app.himeguri.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.himeguri.data.AppData
import app.himeguri.data.Tag
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// ---- 週インデックス計算（日曜始まり） ----

private fun startOfWeek(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value % 7).toLong())

private val BASE_SUNDAY: LocalDate = startOfWeek(LocalDate.of(1900, 1, 1))
private val WEEK_COUNT: Int =
    ChronoUnit.WEEKS.between(BASE_SUNDAY, startOfWeek(LocalDate.of(2200, 12, 31))).toInt() + 1

private fun weekIndexOf(d: LocalDate): Int =
    ChronoUnit.WEEKS.between(BASE_SUNDAY, startOfWeek(d)).toInt()

private fun weekStart(index: Int): LocalDate = BASE_SUNDAY.plusWeeks(index.toLong())

/** 指定の週が画面の縦中央に来るようにスクロールする（行の高さは固定）。 */
private suspend fun LazyListState.centerWeek(index: Int, rowPx: Int, animate: Boolean) {
    val viewport = layoutInfo.viewportSize.height
    val target = (index.toLong() * rowPx - (viewport - rowPx) / 2).coerceAtLeast(0L)
    val item = (target / rowPx).toInt()
    val offset = (target % rowPx).toInt()
    if (animate) animateScrollToItem(item, offset) else scrollToItem(item, offset)
}

private val WEEKDAY_LABELS = listOf("日", "月", "火", "水", "木", "金", "土")

private fun jpWeekday(d: LocalDate): String = WEEKDAY_LABELS[d.dayOfWeek.value % 7]

@Composable
private fun weekdayColor(dow: DayOfWeek, default: Color): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (dow) {
        DayOfWeek.SUNDAY -> if (dark) Color(0xFFEF9A9A) else Color(0xFFD32F2F)
        DayOfWeek.SATURDAY -> if (dark) Color(0xFF90CAF9) else Color(0xFF1976D2)
        else -> default
    }
}

// ---- 画面 ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    data: AppData,
    onToggleTag: (epochDay: Long, tagId: Long) -> Unit,
    onOpenManage: () -> Unit,
    onOpenTags: () -> Unit,
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    // 最後に「今日を中心」にした日付。日付が変わったら再度中心に戻す
    var lastCenteredDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var recenterRequest by remember { mutableIntStateOf(0) }
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var panelDay by remember { mutableStateOf(selectedDay) } // 閉じるアニメーション中の表示用

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (weekIndexOf(today) - 2).coerceAtLeast(0)
    )

    val config = LocalConfiguration.current
    val rowHeight: Dp = remember(config.screenHeightDp) {
        // おおよそ6週分が見える高さ
        ((config.screenHeightDp - 170) / 6).coerceIn(64, 150).dp
    }
    val rowPx = with(LocalDensity.current) { rowHeight.roundToPx() }

    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }

    // 起動時・日付変更時・「今日」ボタンで今週を中央へ
    LaunchedEffect(today, recenterRequest, rowPx) {
        val todayEpoch = today.toEpochDay()
        if (recenterRequest == 0 && lastCenteredDay == todayEpoch) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        listState.centerWeek(weekIndexOf(today), rowPx, animate = recenterRequest > 0)
        lastCenteredDay = todayEpoch
    }

    // 日を選んだら、下部パネルで隠れないようにその週を見える位置へ
    LaunchedEffect(selectedDay) {
        val day = selectedDay ?: return@LaunchedEffect
        panelDay = day
        delay(350) // パネル展開アニメーションを待つ
        val idx = weekIndexOf(LocalDate.ofEpochDay(day))
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == idx }
        val fullyVisible = item != null && item.offset >= 0 &&
            item.offset + item.size <= info.viewportSize.height
        if (!fullyVisible) listState.centerWeek(idx, rowPx, animate = true)
    }

    BackHandler(enabled = selectedDay != null) { selectedDay = null }

    val titleMonth by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val center = info.viewportSize.height / 2
            val idx = info.visibleItemsInfo
                .firstOrNull { it.offset <= center && it.offset + it.size > center }?.index
                ?: listState.firstVisibleItemIndex
            YearMonth.from(weekStart(idx).plusDays(3)) // 週の過半数が属する月
        }
    }

    val visibleTags = remember(data.tags) { data.tags.filter { it.visible } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${titleMonth.year}年${titleMonth.monthValue}月") },
                actions = {
                    Button(
                        onClick = { recenterRequest++ },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) { Text("今日に戻る", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = onOpenManage) { Text("管理") }
                },
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selectedDay != null,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                val day = selectedDay ?: panelDay
                if (day != null) {
                    TagPickerPanel(
                        date = LocalDate.ofEpochDay(day),
                        tags = visibleTags,
                        assigned = data.tagsOn(LocalDate.ofEpochDay(day), visibleTags).map { it.id }.toSet(),
                        onToggle = { tagId -> onToggleTag(day, tagId) },
                        onClose = { selectedDay = null },
                        onOpenTags = onOpenTags,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            WeekdayHeader()
            HorizontalDivider()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                items(count = WEEK_COUNT, key = { it }) { index ->
                    WeekRow(
                        start = weekStart(index),
                        height = rowHeight,
                        today = today,
                        selectedDay = selectedDay,
                        data = data,
                        visibleTags = visibleTags,
                        onDayClick = { epochDay ->
                            selectedDay = if (selectedDay == epochDay) null else epochDay
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        WEEKDAY_LABELS.forEachIndexed { i, label ->
            val dow = if (i == 0) DayOfWeek.SUNDAY else DayOfWeek.of(i)
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = weekdayColor(dow, MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}

@Composable
private fun WeekRow(
    start: LocalDate,
    height: Dp,
    today: LocalDate,
    selectedDay: Long?,
    data: AppData,
    visibleTags: List<Tag>,
    onDayClick: (Long) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        for (i in 0 until 7) {
            val date = start.plusDays(i.toLong())
            val epochDay = date.toEpochDay()
            val tags = data.tagsOn(date, visibleTags)
            DayCell(
                date = date,
                height = height,
                isToday = date == today,
                isSelected = selectedDay == epochDay,
                tags = tags,
                onClick = { onDayClick(epochDay) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

private val DAY_HEADER_HEIGHT = 26.dp
private val TAG_LINE_HEIGHT = 14.dp

@Composable
private fun DayCell(
    date: LocalDate,
    height: Dp,
    isToday: Boolean,
    isSelected: Boolean,
    tags: List<Tag>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val month = date.monthValue
    val strong = highlightColor(dark)
    val onStrong = onHighlightColor(dark)
    // 背景は月ごとの薄い色。区切り線はウィジェットと同じ控えめな半透明
    val lineColor = if (dark) Color(0x33FFFFFF) else Color(0x24000000)
    val isLastColumn = date.dayOfWeek == DayOfWeek.SATURDAY
    // 今日・選択日は内側に余白を取った角丸（ウィジェットと同じ見た目）
    val shape = RoundedCornerShape(8.dp)
    val innerBorder = when {
        !isSelected -> Modifier
        isToday -> Modifier.border(1.5.dp, onStrong, shape)
        else -> Modifier.border(1.5.dp, strong, shape)
    }

    Column(
        modifier
            .background(monthTint(month, dark))
            .drawBehind {
                val w = 1.dp.toPx()
                val inset = 6.dp.toPx()
                // 週の区切り（横）
                drawLine(lineColor, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
                // 日の区切り（縦、上下を少し空ける）
                if (!isLastColumn) {
                    drawLine(lineColor, Offset(size.width - w / 2, inset), Offset(size.width - w / 2, size.height - inset), w)
                }
            }
            .clipToBounds()
            .clickable(onClick = onClick)
            .padding(3.dp)
            .fillMaxSize()
            .clip(shape)
            .then(if (isToday) Modifier.background(strong) else Modifier)
            .then(innerBorder)
            .padding(horizontal = 2.dp, vertical = 1.dp)
    ) {
        Row(
            Modifier.height(DAY_HEADER_HEIGHT - 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    fontSize = 12.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) onStrong else weekdayColor(date.dayOfWeek, cs.onSurface),
                    maxLines = 1,
                )
            }
            if (date.dayOfMonth == 1) {
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "${date.monthValue}月",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) onStrong else strong,
                    maxLines = 1,
                )
            }
        }

        if (tags.isNotEmpty()) {
            val maxLines = ((height - DAY_HEADER_HEIGHT - 6.dp) / TAG_LINE_HEIGHT).toInt().coerceAtLeast(1)
            val overflow = tags.size > maxLines
            val shown = if (overflow) tags.take(maxLines - 1) else tags
            shown.forEach { TagLabel(it) }
            if (overflow) {
                Text(
                    text = "+${tags.size - shown.size}",
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = if (isToday) onStrong else cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp, top = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun TagLabel(tag: Tag) {
    val c = tagColor(tag.color)
    Text(
        text = tag.name,
        color = onTagColor(c),
        fontSize = 9.sp,
        lineHeight = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        modifier = Modifier
            .padding(top = 2.dp)
            .fillMaxWidth()
            .background(c, RoundedCornerShape(3.dp))
            .padding(horizontal = 2.dp, vertical = 0.5.dp),
    )
}

@Composable
fun ColorDot(color: Color, size: Dp = 12.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .background(color, CircleShape)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagPickerPanel(
    date: LocalDate,
    tags: List<Tag>,
    assigned: Set<Long>,
    onToggle: (Long) -> Unit,
    onClose: () -> Unit,
    onOpenTags: () -> Unit,
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 4.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${date.year}年${date.monthValue}月${date.dayOfMonth}日（${jpWeekday(date)}）",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "閉じる")
                }
            }
            if (tags.isEmpty()) {
                Text(
                    "表示中のタグがありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenTags) { Text("タグを追加する") }
            } else {
                FlowRow(
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { tag ->
                        val selected = tag.id in assigned
                        val c = tagColor(tag.color)
                        FilterChip(
                            selected = selected,
                            onClick = { onToggle(tag.id) },
                            label = { Text(tag.name) },
                            leadingIcon = {
                                // 選択の有無でチップの幅が変わらないよう、同じ大きさの枠に収める
                                Box(
                                    Modifier.size(FilterChipDefaults.IconSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    } else {
                                        ColorDot(c)
                                    }
                                }
                            },
                            // 選択中はカレンダーのラベルと同じ配色（タグ色の塗り＋同じ文字色）
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c,
                                selectedLabelColor = onTagColor(c),
                                selectedLeadingIconColor = onTagColor(c),
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = c,
                                selectedBorderColor = c,
                                borderWidth = 1.dp,
                                selectedBorderWidth = 1.dp,
                            ),
                        )
                    }
                }
            }
        }
    }
}
