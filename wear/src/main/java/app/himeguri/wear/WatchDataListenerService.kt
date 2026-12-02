package app.himeguri.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService

/** アプリを開いていないときも、スマホから届いたデータを保存してタイルを更新する */
class WatchDataListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { e ->
            if (e.type == DataEvent.TYPE_CHANGED) {
                WatchStore.parse(e.dataItem)?.let { WatchStore.save(applicationContext, it) }
            }
        }
    }
}
