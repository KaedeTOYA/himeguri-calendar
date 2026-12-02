package app.himeguri.wear

import android.content.Context
import android.util.Log
import app.himeguri.data.AppData
import app.himeguri.data.AppDataJson
import app.himeguri.data.WearSync
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/** スマホ → ウォッチ：データを送る（ウォッチが無ければ何もしない） */
object PhoneWearSync {
    private const val TAG = "PhoneWearSync"

    suspend fun publish(context: Context, data: AppData) {
        try {
            val trimmed = WearSync.trimmedForWatch(data, LocalDate.now().toEpochDay())
            val request = PutDataMapRequest.create(WearSync.PATH_DATA).apply {
                dataMap.putString(WearSync.KEY_JSON, AppDataJson.encode(trimmed))
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request).await()
        } catch (e: Exception) {
            // Google Play 開発者サービスが無い端末などでは同期しないだけ
            Log.i(TAG, "ウォッチへの送信をスキップ: ${e.message}")
        }
    }
}
