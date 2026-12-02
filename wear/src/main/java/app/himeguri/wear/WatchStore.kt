package app.himeguri.wear

import android.content.Context
import androidx.wear.tiles.TileService
import app.himeguri.data.AppData
import app.himeguri.data.AppDataJson
import app.himeguri.data.WearSync
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import java.io.File

/** ウォッチ側で、スマホから最後に受け取ったデータを覚えておく（アプリ・タイルで共通） */
object WatchStore {
    private fun file(context: Context) = File(context.filesDir, "watch-cache.json")

    fun load(context: Context): AppData? =
        runCatching { AppDataJson.decode(file(context).readText()) }.getOrNull()

    /** 保存してタイルにも描き直しを頼む（タイル自身が保存するときは updateTile = false） */
    fun save(context: Context, data: AppData, updateTile: Boolean = true) {
        runCatching { file(context).writeText(AppDataJson.encode(data)) }
        if (updateTile) TileService.getUpdater(context).requestUpdate(TodayTileService::class.java)
    }

    /** スマホに「この日のこのタグを付け外しして」と伝える。伝えられたら true */
    suspend fun sendToggle(context: Context, epochDay: Long, tagId: Long): Boolean = try {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        nodes.forEach { node ->
            Wearable.getMessageClient(context)
                .sendMessage(node.id, WearSync.PATH_TOGGLE, WearSync.encodeToggle(epochDay, tagId))
                .await()
        }
        nodes.isNotEmpty()
    } catch (e: Exception) {
        false
    }

    fun parse(item: DataItem): AppData? {
        if (item.uri.path != WearSync.PATH_DATA) return null
        val json = DataMapItem.fromDataItem(item).dataMap.getString(WearSync.KEY_JSON) ?: return null
        return runCatching { AppDataJson.decode(json) }.getOrNull()
    }
}
