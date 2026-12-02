package app.himeguri.data

import android.content.Context
import android.net.Uri
import androidx.glance.appwidget.updateAll
import app.himeguri.wear.PhoneWearSync
import app.himeguri.widget.WeekWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.OutputStream
import java.io.File
import java.time.LocalDate

/** アプリ本体とウィジェットで共有するデータの置き場所（プロセス内で1つ）。 */
object AppRepository {
    private lateinit var appContext: Context
    private lateinit var store: AppDataStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (::store.isInitialized) return
        appContext = context.applicationContext
        store = AppDataStore(File(appContext.filesDir, "data.json"))
        _data.value = store.load()
        // 起動時にもウォッチへ最新を送っておく（内容が同じなら何も起きない）
        scope.launch { PhoneWearSync.publish(appContext, _data.value) }
    }

    /** 今日の日付を更新する。日付が変わっていたら true */
    fun refreshToday(): Boolean {
        val now = LocalDate.now()
        val changed = _today.value != now
        _today.value = now
        return changed
    }

    /** アプリを開いたときなど：日付が変わっていたらウィジェットも描き直す */
    fun refreshTodayAndWidget() {
        if (refreshToday()) scope.launch {
            WeekWidget().updateAll(appContext)
            PhoneWearSync.publish(appContext, _data.value) // ウォッチに送る範囲は今日基準
        }
    }

    fun modify(transform: (AppData) -> AppData) {
        _data.update(transform)
        scope.launch {
            // 常に最新状態を書くので、保存の順序が前後しても最後は最新になる
            saveMutex.withLock { store.save(_data.value) }
            WeekWidget().updateAll(appContext)
            PhoneWearSync.publish(appContext, _data.value)
        }
    }

    /** 現在のデータを、ユーザーが選んだファイルへ書き出す */
    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val bytes = store.encode(_data.value).toByteArray(Charsets.UTF_8)
        openForWrite(uri).use { it.write(bytes) }
    }

    private fun openForWrite(uri: Uri): OutputStream {
        val resolver = appContext.contentResolver
        // "wt"（切り詰め）に対応しない保存先もあるので "w" にフォールバック
        return try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: Exception) {
            null
        } ?: resolver.openOutputStream(uri, "w")
            ?: throw FileNotFoundException("書き込み先を開けません")
    }

    /** ユーザーが選んだファイルからデータを読む（まだ反映はしない） */
    suspend fun readBackup(uri: Uri): AppData = withContext(Dispatchers.IO) {
        val text = appContext.contentResolver.openInputStream(uri)
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw FileNotFoundException("ファイルを開けません")
        store.decode(text)
    }

    /** データ全体を置き換える */
    fun replaceAll(data: AppData) = modify { data }
}
