package app.himeguri.data

import android.util.AtomicFile
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** 端末内の JSON ファイルにデータを保存する。 */
class AppDataStore(file: File) {
    private val atomicFile = AtomicFile(file)
    private val backupFile = File(file.parentFile, file.name + ".broken")

    fun load(): AppData {
        val text = try {
            String(atomicFile.readFully(), Charsets.UTF_8)
        } catch (e: FileNotFoundException) {
            return AppData()
        }
        return try {
            AppDataJson.fromJson(JSONObject(text))
        } catch (e: Exception) {
            Log.e(TAG, "データの読み込みに失敗しました。退避して空で開始します", e)
            backupFile.writeText(text)
            AppData()
        }
    }

    @Synchronized
    fun save(data: AppData) {
        val out = atomicFile.startWrite()
        try {
            out.write(AppDataJson.encode(data).toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(out)
        } catch (e: IOException) {
            atomicFile.failWrite(out)
            Log.e(TAG, "保存に失敗しました", e)
        }
    }

    /** バックアップ用の JSON 文字列にする */
    fun encode(data: AppData): String = AppDataJson.encode(data, pretty = true)

    /** バックアップの JSON 文字列を読む。形式が違えば例外 */
    fun decode(text: String): AppData = AppDataJson.decode(text)

    private companion object {
        const val TAG = "AppDataStore"
    }
}
