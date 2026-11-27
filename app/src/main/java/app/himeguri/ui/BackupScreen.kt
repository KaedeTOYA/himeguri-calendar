package app.himeguri.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.himeguri.data.AppData
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    currentData: AppData,
    onBack: () -> Unit,
    exportData: suspend (Uri) -> Result<Unit>,
    readBackup: suspend (Uri) -> Result<AppData>,
    applyImport: (AppData) -> Unit,
) {
    var pendingImport by remember { mutableStateOf<AppData?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            val r = exportData(uri)
            snackbar.showSnackbar(if (r.isSuccess) "書き出しました" else "書き出しに失敗しました")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            readBackup(uri)
                .onSuccess { pendingImport = it }
                .onFailure { snackbar.showSnackbar("読み込めませんでした（ひめぐりカレンダーのデータではないか、壊れています）") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("保存・復元") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            ActionRow(
                title = "データを書き出す",
                description = "今のデータをファイルに保存します。保存先はスマホ内やGoogleドライブなどから選べます。",
                onClick = { exportLauncher.launch("himeguri-${LocalDate.now()}.json") },
            )
            HorizontalDivider()
            ActionRow(
                title = "データを読み込む",
                description = "書き出したファイルから復元します。今のデータは置き換えられます。",
                onClick = {
                    // Google ドライブ等では JSON の MIME が付かないことがあるので広めに
                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                },
            )
            HorizontalDivider()
            Text(
                text = "今のデータ：タグ ${currentData.tags.size}件・${currentData.assignments.size}日分",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    pendingImport?.let { incoming ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("データを読み込む") },
            text = {
                Text(
                    "読み込むデータ：タグ ${incoming.tags.size}件・${incoming.assignments.size}日分\n\n" +
                        "今のデータ（タグ ${currentData.tags.size}件・${currentData.assignments.size}日分）は" +
                        "すべて置き換えられます。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    applyImport(incoming)
                    pendingImport = null
                    scope.launch { snackbar.showSnackbar("読み込みました") }
                }) { Text("置き換える", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("キャンセル") }
            },
        )
    }
}

@Composable
private fun ActionRow(title: String, description: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        },
    )
}
