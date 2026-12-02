package app.himeguri.wear

import app.himeguri.data.AppRepository
import app.himeguri.data.WearSync
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.time.LocalDate

/** ウォッチ → スマホ：付け外しの依頼を受けて反映する */
class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearSync.PATH_TOGGLE) return
        val (epochDay, tagId) = WearSync.decodeToggle(event.data) ?: return
        AppRepository.init(applicationContext)
        AppRepository.modify { it.toggle(LocalDate.ofEpochDay(epochDay), tagId) }
    }
}
