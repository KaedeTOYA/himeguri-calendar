package app.himeguri

import android.app.Application
import app.himeguri.data.AppRepository

class HimeguriApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppRepository.init(this)
    }
}
