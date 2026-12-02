package app.himeguri.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Checkbox
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import app.himeguri.data.AppData
import app.himeguri.data.Tag
import app.himeguri.data.WearSync
import app.himeguri.ui.tagColor
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WatchApp() }
    }
}

private val WEEKDAYS = listOf("日", "月", "火", "水", "木", "金", "土")

@Composable
private fun WatchApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(WatchStore.load(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    var today by remember { mutableStateOf(LocalDate.now()) }

    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }

    // スマホから届いたデータを受け取る
    DisposableEffect(Unit) {
        val client = Wearable.getDataClient(context)
        val listener = DataClient.OnDataChangedListener { events ->
            events.forEach { e ->
                if (e.type == DataEvent.TYPE_CHANGED) {
                    WatchStore.parse(e.dataItem)?.let {
                        data = it
                        WatchStore.save(context, it)
                    }
                }
            }
        }
        client.addListener(listener)
        onDispose { client.removeListener(listener) }
    }

    // 起動時：すでに届いているデータを読む
    LaunchedEffect(Unit) {
        try {
            val buffer = Wearable.getDataClient(context).dataItems.await()
            try {
                buffer.firstNotNullOfOrNull { WatchStore.parse(it) }?.let {
                    data = it
                    WatchStore.save(context, it)
                }
            } finally {
                buffer.release()
            }
        } catch (e: Exception) {
            // 受け取れなければ覚えているデータのまま
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(3000)
            message = null
        }
    }

    // 付け外し：画面はすぐ変え、スマホに伝える。伝えられなければ元に戻す
    fun toggle(tagId: Long) {
        val before = data ?: return
        val day = today
        val after = before.toggle(day, tagId)
        data = after
        scope.launch {
            val sent = WatchStore.sendToggle(context, day.toEpochDay(), tagId)
            if (sent) {
                WatchStore.save(context, after)
            } else {
                data = before
                message = "スマホに接続できません"
            }
        }
    }

    MaterialTheme {
        val listState = rememberScalingLazyListState()
        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                // 最初の項目を真ん中に寄せず、上から詰めて並べる
                autoCentering = null,
                contentPadding = PaddingValues(top = 28.dp, bottom = 32.dp, start = 8.dp, end = 8.dp),
            ) {
                item {
                    ListHeader(modifier = Modifier.height(32.dp)) {
                        Text(
                            "${today.monthValue}/${today.dayOfMonth}（${WEEKDAYS[today.dayOfWeek.value % 7]}）",
                            style = MaterialTheme.typography.caption1,
                        )
                    }
                }
                message?.let { msg ->
                    item {
                        Text(
                            msg,
                            color = MaterialTheme.colors.error,
                            style = MaterialTheme.typography.caption2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                val d = data
                val tags = d?.tags?.filter { it.visible }.orEmpty()
                when {
                    d == null -> item {
                        Text(
                            "スマホでひめぐりを開いてください",
                            style = MaterialTheme.typography.body2,
                            textAlign = TextAlign.Center,
                        )
                    }
                    tags.isEmpty() -> item {
                        Text(
                            "表示中のタグがありません",
                            style = MaterialTheme.typography.body2,
                            textAlign = TextAlign.Center,
                        )
                    }
                    else -> items(tags, key = { it.id }) { tag ->
                        TagToggle(tag = tag, on = d.isTagOn(tag, today), onToggle = { toggle(tag.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TagToggle(tag: Tag, on: Boolean, onToggle: () -> Unit) {
    val c = tagColor(tag.color)
    ToggleChip(
        checked = on,
        onCheckedChange = { onToggle() },
        label = {
            Text(
                tag.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.caption1,
            )
        },
        appIcon = {
            Box(
                Modifier
                    .size(8.dp)
                    .background(c, CircleShape)
            )
        },
        toggleControl = { Checkbox(checked = on, modifier = Modifier.scale(0.8f)) },
        colors = ToggleChipDefaults.toggleChipColors(
            checkedStartBackgroundColor = c.copy(alpha = 0.55f),
            checkedEndBackgroundColor = c.copy(alpha = 0.30f),
        ),
        // 標準の部品は大きいので、高さと余白を詰める
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
    )
}
