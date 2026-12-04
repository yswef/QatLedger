package ye.qatledger.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.reminder.ReminderScheduler
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/** تذكير يومي محلي: إشعار إن لم يُقفل اليوم */
@Composable
fun ReminderScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var hour by remember(settings?.reminderHour) { mutableIntStateOf(settings?.reminderHour ?: 20) }
    var minute by remember(settings?.reminderMinute) { mutableIntStateOf(settings?.reminderMinute ?: 0) }
    var enabled by remember(settings?.reminderEnabled) { mutableStateOf(settings?.reminderEnabled ?: false) }
    var msg by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        msg = if (granted) "تم السماح بالإشعارات" else "لم يُسمح بالإشعارات — لن يظهر التذكير"
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        SubScreenHeader("تذكير يومي", "لا يحتاج إنترنت", onBack)
        Column(Modifier.padding(14.dp)) {
            LabeledChoices("الحالة", listOf("معطّل", "مفعّل"), if (enabled) 1 else 0) { enabled = it == 1 }
            Spacer(Modifier.height(12.dp))
            LabeledChoices(
                "الساعة", (6..23).map { "%02d".format(it) },
                (hour - 6).coerceIn(0, 17)
            ) { hour = it + 6 }
            Spacer(Modifier.height(10.dp))
            LabeledChoices(
                "الدقيقة", listOf("00", "15", "30", "45"),
                listOf(0, 15, 30, 45).indexOf(minute).coerceAtLeast(0)
            ) { minute = listOf(0, 15, 30, 45)[it] }
            msg?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFF2E9E63)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth()) {
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                scope.launch {
                    container.settings.set(SettingsKeys.REMINDER, enabled.toString())
                    container.settings.set(SettingsKeys.REMINDER_HOUR, hour.toString())
                    container.settings.set(SettingsKeys.REMINDER_MINUTE, minute.toString())
                    if (enabled) ReminderScheduler.schedule(context, hour, minute) else ReminderScheduler.cancel(context)
                    msg = if (enabled) "سيصلك إشعار يومياً الساعة %02d:%02d".format(hour, minute) else "تم إلغاء التذكير"
                }
            }
            Spacer(Modifier.height(12.dp))
            NoteBox("التذكير يُطلق إشعاراً محلياً على جهازك فقط. لا يُرسل أي شيء لأي جهة، ولا يستخدم إنترنت أو سيرفر.")
        }
    }
}
