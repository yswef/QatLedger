package ye.qatledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.data.reminder.ReminderScheduler
import ye.qatledger.ui.QatAppShell
import ye.qatledger.ui.screens.lock.LockScreen

/**
 * نشاط واحد، Compose بالكامل، اتجاه RTL إجباري.
 * يتحقق من القفل المحلي (PIN/بصمة) قبل عرض التطبيق، ويضبط التذكير اليومي.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as QatApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            var unlocked by remember { mutableStateOf(false) }

            // التذكير اليومي: يُجدول/يُلغى حسب الإعداد (بلا إنترنت)
            val s = settings
            androidx.compose.runtime.LaunchedEffect(s?.reminderEnabled, s?.reminderHour, s?.reminderMinute) {
                if (s == null) return@LaunchedEffect
                if (s.reminderEnabled) {
                    ReminderScheduler.schedule(this@MainActivity, s.reminderHour, s.reminderMinute)
                } else {
                    ReminderScheduler.cancel(this@MainActivity)
                }
            }

            // شاشة القفل تظهر فوق الثيم المختار (تبقى متسقة بصرياً)
            val preset = ye.qatledger.ui.theme.ThemePresets.byId(s?.themeId ?: "glass_light")
            val locked = s?.pinEnabled == true && !unlocked
            if (locked) {
                ye.qatledger.ui.theme.QatTheme(preset = preset) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(Modifier.fillMaxSize()) {
                            LockScreen(
                                pinManager = container.pinManager,
                                biometricEnabled = s?.biometricEnabled == true,
                                onUnlocked = { unlocked = true }
                            )
                        }
                    }
                }
            } else {
                QatAppShell(container)
            }
        }
    }
}
