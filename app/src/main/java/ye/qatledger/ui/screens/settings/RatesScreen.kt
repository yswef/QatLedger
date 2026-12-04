package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * أسعار الصرف — يدوية بالكامل (لا يُجلب سعر من الإنترنت أبداً).
 * الافتراضيات: 1 ر.س = 140 ر.ي · 1 $ = 530 ر.ي.
 * كل تعديل يُحفظ كسجل سعر بتار��خ سريانه (حتى تبقى التقارير القديمة صحيحة).
 */
@Composable
fun RatesScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var sar by remember(settings?.sarRate) { mutableStateOf((settings?.sarRate ?: 140).toString()) }
    var usd by remember(settings?.usdRate) { mutableStateOf((settings?.usdRate ?: 530).toString()) }
    var saved by remember { mutableStateOf<String?>(null) }

    val sarValue = sar.toLongOrNull() ?: 0
    val usdValue = usd.toLongOrNull() ?: 0

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("أسعار الصرف", "تُعدَّل يدوياً · لا اتصال بالإنترنت", onBack)
        Column(Modifier.padding(14.dp)) {
            NoteBox("الريال اليمني هو عملة الدفتر. الأسعار تُستخدم للعرض فقط، ولا تُغيَّر بها أي مبالغ مسجّلة.")
            SectionHeader("الريال السعودي")
            QatTextField("كم ريال يمني يساوي 1 ريال سعودي؟", sar, { sar = it.filter { c -> c.isDigit() } }, numeric = true)
            SectionHeader("الدولار الأمريكي")
            QatTextField("كم ريال يمني يساوي 1 دولار؟", usd, { usd = it.filter { c -> c.isDigit() } }, numeric = true)

            Spacer(Modifier.height(10.dp))
            if (sarValue > 0 && usdValue > 0) {
                NoteBox(
                    "معاينة: 100,000 ر.ي = ${Money.format((100_000.0 / sarValue).toLong())} ر.س = " +
                        "${String.format("%.1f", 100_000.0 / usdValue)} $"
                )
            }
            saved?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFF2E9E63)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ الأسعار", Modifier.fillMaxWidth(), enabled = sarValue > 0 && usdValue > 0) {
                scope.launch {
                    container.settings.setRates(sarValue, usdValue)
                    container.audit.log(
                        entity = "settings", entityId = 0,
                        action = ye.qatledger.domain.model.AuditAction.UPDATE,
                        after = "أسعار الصرف: 1 ر.س = $sarValue · 1 $ = $usdValue"
                    )
                    saved = "تم الحفظ — يُسجَّل السعر بتاريخ سريانه"
                }
            }
        }
    }
}
