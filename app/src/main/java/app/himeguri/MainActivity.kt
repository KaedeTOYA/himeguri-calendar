package app.himeguri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.himeguri.data.AppRepository
import app.himeguri.ui.BackupScreen
import app.himeguri.ui.CalendarScreen
import app.himeguri.ui.ManageScreen
import app.himeguri.ui.HimeguriTheme
import app.himeguri.ui.TagsScreen

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        AppRepository.refreshTodayAndWidget()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HimeguriTheme {
                App()
            }
        }
    }
}

private enum class Screen { Calendar, Manage, Tags, Backup }

@Composable
private fun App(vm: CalendarViewModel = viewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    // 画面の履歴（カンマ区切りで保存して、画面回転などでも維持する）
    var stackText by rememberSaveable { mutableStateOf(Screen.Calendar.name) }
    val stack = stackText.split(",").map { Screen.valueOf(it) }
    val current = stack.last()
    fun push(s: Screen) { stackText = (stack + s).joinToString(",") { it.name } }
    fun pop() { if (stack.size > 1) stackText = stack.dropLast(1).joinToString(",") { it.name } }

    // 画面を行き来してもカレンダーのスクロール位置・選択日を保持する
    val stateHolder = rememberSaveableStateHolder()
    BackHandler(enabled = stack.size > 1) { pop() }

    stateHolder.SaveableStateProvider(current.name) {
        when (current) {
            Screen.Calendar -> CalendarScreen(
                data = data,
                onToggleTag = vm::toggleTag,
                onOpenManage = { push(Screen.Manage) },
                onOpenTags = { push(Screen.Tags) },
            )
            Screen.Manage -> ManageScreen(
                onBack = ::pop,
                onOpenTags = { push(Screen.Tags) },
                onOpenBackup = { push(Screen.Backup) },
            )
            Screen.Tags -> TagsScreen(
                tags = data.tags,
                onBack = ::pop,
                onAdd = vm::addTag,
                onUpdate = vm::updateTag,
                onVisibleChange = vm::setTagVisible,
                onDelete = vm::deleteTag,
                onReorder = vm::reorderTags,
            )
            Screen.Backup -> BackupScreen(
                currentData = data,
                onBack = ::pop,
                exportData = { uri -> runCatching { AppRepository.exportTo(uri) } },
                readBackup = { uri -> runCatching { AppRepository.readBackup(uri) } },
                applyImport = AppRepository::replaceAll,
            )
        }
    }
}
