package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/** اسم الشركة ومدينة الاعتماد — يظهران في العقد والتقارير المصدَّرة */
@Composable
fun CompanyEditScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var name by remember(settings?.companyName) { mutableStateOf(settings?.companyName ?: "") }
    var city by remember(settings?.city) { mutableStateOf(settings?.city ?: "صنعاء") }
    var saved by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("بيانات الشركة", "تظهر في العقد والتقارير", onBack)
        Column(Modifier.padding(14.dp)) {
            QatTextField("اسم الشركة / الصندوق", name, { name = it })
            Spacer(Modifier.height(10.dp))
            QatTextField("مدينة الاعتماد (موضع توقيع العقد)", city, { city = it })
            saved?.let { Spacer(Modifier.height(10.dp)); NoteBox(it, Color(0xFF2E9E63)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && city.isNotBlank()) {
                scope.launch {
                    container.settings.set(SettingsKeys.COMPANY, name.trim())
                    container.settings.set(SettingsKeys.CITY, city.trim())
                    saved = "تم الحفظ — سيتحدّث العقد المولَّد تلقائياً"
                }
            }
            Spacer(Modifier.height(12.dp))
            NoteBox("اسم الشركة الآن: ${settings?.companyName ?: "—"} · المدينة: ${settings?.city ?: "—"}")
        }
    }
}
