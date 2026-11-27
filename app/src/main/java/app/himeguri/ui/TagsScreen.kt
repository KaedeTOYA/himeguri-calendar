package app.himeguri.ui

import androidx.compose.foundation.background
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
    onAdd: (name: String, color: Int, weeklyDays: Int) -> Unit,
    onUpdate: (id: Long, name: String, color: Int, weeklyDays: Int) -> Unit,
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
            initialWeeklyDays = 0,
            isNew = true,
            onConfirm = { name, color, weekly ->
                onAdd(name, color, weekly)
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
            initialWeeklyDays = tag.currentWeeklyDays,
            isNew = false,
            onConfirm = { name, color, weekly ->
                onUpdate(tag.id, name, color, weekly)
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
            val weekly = tag.currentWeeklyDays
            Text(if (weekly != 0) "$visibility\n毎週 ${weekdaysText(weekly)}" else visibility)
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
    initialWeeklyDays: Int,
    isNew: Boolean,
    onConfirm: (name: String, color: Int, weeklyDays: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember {
        mutableStateOf(TextFieldValue(initialName, selection = TextRange(initialName.length)))
    }
    var weeklyEnabled by remember { mutableStateOf(initialWeeklyDays != 0) }
    // 週次をオフにしても選んだ曜日は覚えておく（再度オンにしたとき用）
    var weeklyDays by remember { mutableIntStateOf(initialWeeklyDays) }
    val effectiveWeekly = if (weeklyEnabled) weeklyDays else 0
    var color by remember { mutableIntStateOf(initialColor) }
    val submit = { if (name.text.isNotBlank()) onConfirm(name.text.trim(), color, effectiveWeekly) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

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
                        .clickable { weeklyEnabled = !weeklyEnabled },
                ) {
                    Checkbox(checked = weeklyEnabled, onCheckedChange = { weeklyEnabled = it })
                    Text("週次予定", style = MaterialTheme.typography.labelLarge)
                }
                if (weeklyEnabled) {
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                        Row(Modifier.fillMaxWidth()) {
                            WEEKDAY_NAMES.forEachIndexed { i, label ->
                                val bit = 1 shl i
                                val checked = weeklyDays and bit != 0
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { weeklyDays = weeklyDays xor bit }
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
                                        checked = checked,
                                        onCheckedChange = { weeklyDays = weeklyDays xor bit },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            weeklyDays == 0 -> "曜日を選んでください（選ばないと週次なしになります）"
                            isNew -> "今日から毎週 ${weekdaysText(weeklyDays)} に付きます"
                            else -> "変更は今日から適用されます（過去の日はそのまま）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (initialWeeklyDays != 0) {
                    Text(
                        "今日から週次なしになります（過去の日はそのまま）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

/** 曜日ビット集合 → 「月・木」 */
private fun weekdaysText(days: Int): String =
    WEEKDAY_NAMES.filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString("・")
