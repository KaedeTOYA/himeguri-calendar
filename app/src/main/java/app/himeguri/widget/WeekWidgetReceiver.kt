package app.himeguri.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import app.himeguri.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // 0時のアラーム・時刻やタイムゾーンの変更：今日を更新して描き直す
            ACTION_REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val pending = goAsync()
                AppRepository.init(context)
                AppRepository.refreshToday()
                scheduleMidnightUpdate(context)
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        glanceAppWidget.updateAll(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        AppRepository.init(context)
        AppRepository.refreshToday()
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        scheduleMidnightUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        context.getSystemService(AlarmManager::class.java).cancel(midnightIntent(context))
    }

    private fun midnightIntent(context: Context): PendingIntent {
        // 注意：ACTION_APPWIDGET_UPDATE はウィジェットIDを付けないと無視されるので専用のアクションを使う
        val intent = Intent(context, WeekWidgetReceiver::class.java).setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REFRESH = "app.himeguri.action.REFRESH_WIDGET"
    }

    /** 日付が変わった直後に今日のハイライト・週を更新する（正確なアラーム権限は不要な範囲で）。 */
    private fun scheduleMidnightUpdate(context: Context) {
        val nextMidnight = LocalDate.now().plusDays(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java).setWindow(
            AlarmManager.RTC_WAKEUP,
            nextMidnight + 1_000L,
            10 * 60 * 1000L,
            midnightIntent(context),
        )
    }
}
