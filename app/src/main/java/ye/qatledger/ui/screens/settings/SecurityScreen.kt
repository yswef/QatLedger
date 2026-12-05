package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.data.security.PinManager
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

@Composable
fun SecurityScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val biometricsOk = remember { PinManager.biometricAvailable(context) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("قفل الدخول", "PIN + بصمة", onBack)
        Column(Modifier.padding(14.dp)) {
            StatCard(
                "الحالة", if (settings?.pinEnabled == true) "مفعّل" else "معطّل",
                modifier = Modifier.fillMaxWidth(),
                accent = if (settings?.pinEnabled == true) Color(0xFF2E9E63) else t.secondary
            )
            SectionHeader("تعيين رمز جديد")
            QatTextField("الرمز (4–6 أرقام)", pin, { pin = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
            Spacer(Modifier.height(8.dp))
            QatTextField("تأكيد الرمز", confirm, { confirm = it.filter { c -> c.isDigit() }.take(6) }, numeric = true)
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            message?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFF2E9E63)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ الرمز", Modifier.fillMaxWidth(), enabled = pin.length >= 4) {
                if (pin != confirm) { error = "الرمزان غير متطابقين"; return@PrimaryButton }
                scope.launch {
                    val ok = container.pinManager.setPin(pin)
                    if (ok) {
                        error = null; message = "تم تعيين الرمز — سيُطلب عند فتح التطبيق"
                        pin = ""; confirm = ""
                    } else error = "الرمز قصير جداً"
                }
            }
            Spacer(Modifier.height(8.dp))
            NoteBox("إذا نسيت الرمز: يمكنك نسخ احتياطي واستعادته، أو إزالة التطبيق وإعادة تثبيته. الرمز لا يُستعاد — لا يُخزَّن نصاً.")
            Spacer(Modifier.height(8.dp))
            SecondaryButton("تعطيل القفل", Modifier.fillMaxWidth(), enabled = settings?.pinEnabled == true) {
                scope.launch {
                    container.pinManager.disablePin()
                    container.settings.set(SettingsKeys.BIOMETRIC, "false")
                    message = "تم تعطيل القفل"
                }
            }

            SectionHeader("البصمة")
            NoteBox(
                if (biometricsOk) "جهازك يدعم البصمة. بعد تفعيلها يمكنك الدخول بالبصمة بدل الرمز."
                else "لا توجد بصمة مسجّلة على هذا الجهاز — استخدم الرمز."
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = if (settings?.biometricEnabled == true) "البصمة مفعّلة ✓" else "تفعيل الدخول بالبصمة",
                modifier = Modifier.fillMaxWidth(),
                enabled = biometricsOk && settings?.pinEnabled == true && settings?.biometricEnabled != true
            ) {
                scope.launch { container.settings.set(SettingsKeys.BIOMETRIC, "true") }
            }
            Spacer(Modifier.height(12.dp))
            NoteBox("البصمة هنا تقفل الوصول للتطبيق فقط، وليست توقيعاً تشفيرياً ملزماً قانونياً. التوقيع الملزم هو توقيع الشريك على السحوبات والعقد داخل التطبيق (بصمة SHA-256).")
            Spacer(Modifier.height(20.dp))
        }
    }
}
