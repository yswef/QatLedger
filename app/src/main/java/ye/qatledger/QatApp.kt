package ye.qatledger

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer

/**
 * نقطة بداية التطبيق. تهيّئ القاعدة والبيانات الأولية على خيط خلفي،
 * وتدير الحاوية اليدوية للتبعيات.
 */
class QatApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch { runCatching { container.initialize() } }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDER, "تذكير الإدخال اليومي",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "تنبيه مسائي لتسجيل حركة اليوم وإقفاله" }
        )
    }

    companion object {
        const val CHANNEL_REMINDER = "daily_reminder"
    }
}
