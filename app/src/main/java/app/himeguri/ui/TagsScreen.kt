package app.himeguri.ui

import androidx.compose.foundation.background
import app.himeguri.data.Repeat
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.himeguri.data.Tag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
    tags: List<Tag>,
    onBack: () -> Unit,
    onAdd: (name: String, color: Int, repeat: Repeat) -> Unit,
    onUpdate: (id: Long, name: String, color: Int, repeat: Repeat) -> Unit,
    onVisibleChange: (id: Long, visible: Boolean) -> Unit,
    onDelete: (id: Long) -> Unit,
    onReorder: (ids: List<Long>) -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Tag?>(null) }
    var deleting by remember { mutableStateOf<Tag?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("タグ") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = "タグを追加")
            }
        },
    ) { padding ->
        if (tags.isEmpty()) {
            Box(
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "右下の＋からタグを追加できます",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // ドラッグ中は画面内だけで並べ替え、指を離したときに保存する
            var ordered by remember(tags) { mutableStateOf(tags) }
            val listState = rememberLazyListState()
            val reorderState = rememberReorderableLazyListState(listState) { from, to ->
                ordered = ordered.toMutableList().apply { add(to.index, removeAt(from.index)) }
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 88.dp,
                ),
            ) {
                items(ordered, key = { it.id }) { tag ->
                    ReorderableItem(reorderState, key = tag.id) { isDragging ->
                        Surface(shadowElevation = if (isDragging) 8.dp else 0.dp) {
                            Column {
                                TagRow(
                                    tag = tag,
                                    onEdit = { editing = tag },
                                    onDelete = { deleting = tag },
                                    onVisibleChange = { onVisibleChange(tag.id, it) },
                                    handle = {
                                        Icon(
                                            Icons.Filled.Menu,
                                            contentDescription = "ドラッグして並べ替え",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .draggableHandle(onDragStopped = {
                                                    onReorder(ordered.map { it.id })
                                                })
                                                .padding(8.dp),
                                        )
                                    },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        TagEditDialog(
            title = "タグを追加",
            confirmLabel = "追加",
            initialName = "",
            initialColor = tags.size % TagPalette.size,
            initialRepeat = Repeat.NONE,
            isNew = true,
            onConfirm = { name, color, repeat ->
                onAdd(name, color, repeat)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }

    editing?.let { tag ->
        TagEditDialog(
            title = "タグを編集",
            confirmLabel = "保存",
            initialName = tag.name,
            initialColor = tag.color,
            initialRepeat = tag.currentRepeat,
            isNew = false,
            onConfirm = { name, color, repeat ->
                onUpdate(tag.id, name, color, repeat)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    deleting?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("タグを削除") },
            text = { Text("「${tag.name}」を削除しますか？\nこのタグが付いているすべての日からも外れます。") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(tag.id)
                    deleting = null
                }) {
                    Text("削除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("キャンセル") }
            },
        )
    }
}

@Composable
private fun TagRow(
    tag: Tag,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onVisibleChange: (Boolean) -> Unit,
    handle: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ListItem(
        modifier = Modifier.clickable(onClick = onEdit),
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                handle()
                ColorDot(tagColor(tag.color), size = 20.dp)
            }
        },
        headlineContent = {
            Text(tag.name, color = if (tag.visible) cs.onSurface else cs.onSurfaceVariant)
        },
        supportingContent = {
            val visibility = if (tag.visible) "カレンダーに表示" else "非表示"
            val repeat = tag.currentRepeat
            Text(if (!repeat.isNone) "$visibility\n${repeatText(repeat)}" else visibility)
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = tag.visible, onCheckedChange = onVisibleChange)
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "名前・色を変更")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "削除")
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColor: Int,
    initialRepeat: Repeat,
    isNew: Boolean,
    onConfirm: (name: String, color: Int, repeat: Repeat) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember {
        mutableStateOf(TextFieldValue(initialName, selection = TextRange(initialName.length)))
    }
    var color by remember { mutableIntStateOf(initialColor) }
    // 定期予定。オフにしても選んだ曜日・日数は覚えておく（再度オンにしたとき用）
    var repeatEnabled by remember { mutableStateOf(!initialRepeat.isNone) }
    var intervalMode by remember { mutableStateOf(initialRepeat.intervalDays > 0) }
    var weekDays by remember { mutableIntStateOf(initialRepeat.days) }
    var intervalDays by remember {
        mutableIntStateOf(if (initialRepeat.intervalDays > 0) initialRepeat.intervalDays else 3)
    }
    val effectiveRepeat = when {
        !repeatEnabled -> Repeat.NONE
        intervalMode -> Repeat.everyNDays(intervalDays)
        else -> Repeat.weekdays(weekDays)
    }
    val submit = { if (name.text.isNotBlank()) onConfirm(name.text.trim(), color, effectiveRepeat) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val hintStyle = MaterialTheme.typography.bodySmall
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("タグ名") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                Spacer(Modifier.height(16.dp))
                Text("色", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow {
                    TagPalette.forEachIndexed { i, c ->
                        val selected = i == color
                        Box(
                            Modifier
                                .padding(4.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { color = i },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = "選択中", tint = onTagColor(c))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { repeatEnabled = !repeatEnabled },
                ) {
                    Checkbox(checked = repeatEnabled, onCheckedChange = { repeatEnabled = it })
                    Text("定期予定", style = MaterialTheme.typography.labelLarge)
                }
                if (repeatEnabled) {
                    // 曜日 / ◯日ごと の切り替え
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !intervalMode,
                            onClick = { intervalMode = false },
                            label = { Text("曜日") },
                        )
                        FilterChip(
                            selected = intervalMode,
                            onClick = { intervalMode = true },
                            label = { Text("◯日ごと") },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    if (!intervalMode) {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            Row(Modifier.fillMaxWidth()) {
                                WEEKDAY_NAMES.forEachIndexed { i, label ->
                                    val bit = 1 shl i
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { weekDays = weekDays xor bit }
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when (i) {
                                                0 -> Color(0xFFD32F2F)
                                                6 -> Color(0xFF1976D2)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Checkbox(
                                            checked = weekDays and bit != 0,
                                            onCheckedChange = { weekDays = weekDays xor bit },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { intervalDays = (intervalDays - 1).coerceAtLeast(MIN_INTERVAL) },
                                enabled = intervalDays > MIN_INTERVAL,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp),
                            ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                            Text(
                                "${intervalDays}日ごと",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(110.dp),
                            )
                            OutlinedButton(
                                onClick = { intervalDays = (intervalDays + 1).coerceAtMost(MAX_INTERVAL) },
                                enabled = intervalDays < MAX_INTERVAL,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp),
                            ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val changed = effectiveRepeat != initialRepeat
                    Text(
                        text = when {
                            !intervalMode && weekDays == 0 -> "曜日を選んでください（選ばないと定期予定なしになります）"
                            isNew || changed -> "今日から${repeatText(effectiveRepeat)}に付きます" +
                                (if (intervalMode) "（今日が1回目）" else "") +
                                (if (!isNew) "。過去の日はそのまま" else "")
                            else -> "変更すると今日から適用されます（過去の日はそのまま）"
                        },
                        style = hintStyle,
                        color = hintColor,
                    )
                } else if (!initialRepeat.isNone) {
                    Text("今日から定期予定なしになります（過去の日はそのまま）", style = hintStyle, color = hintColor)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.text.isNotBlank(),
                onClick = { submit() },
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        },
    )
}

private val WEEKDAY_NAMES = listOf("日", "月", "火", "水", "木", "金", "土")

private const val MIN_INTERVAL = 2
private const val MAX_INTERVAL = 99

/** 曜日ビット集合 → 「月・木」 */
private fun weekdaysText(days: Int): String =
    WEEKDAY_NAMES.filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString("・")

/** 定期予定 → 「毎週 月・木」「3日ごと」 */
private fun repeatText(r: Repeat): String = when {
    r.intervalDays > 0 -> "${r.intervalDays}日ごと"
    r.days != 0 -> "毎週 ${weekdaysText(r.days)}"
    else -> ""
}
