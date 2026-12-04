package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.domain.model.ReserveMode
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * الاحتياطي: ثابت (مبلغ هدف) أو متغيّر (نسبة من ربح اليوم).
 * يُكمَّل تلقائياً كل يوم إقفال، ولا يُسحب منه لتغطية خسارة.
 */
@Composable
fun ReserveScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var modeIndex by remember(settings?.reserveMode) {
        mutableIntStateOf(if (settings?.reserveMode == ReserveMode.VARIABLE) 1 else 0)
    }
    var target by remember(settings?.reserveTarget) { mutableStateOf((settings?.reserveTarget ?: 20_000).toString()) }
    var percent by remember(settings?.reservePercent) { mutableStateOf((settings?.reservePercent ?: 10).toString()) }
    var msg by remember { mutableStateOf<String?>(null) }

    val balance = settings?.reserveBalance ?: 0L
    val targetValue = target.toLongOrNull() ?: 0L

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        SubScreenHeader("الاحتياطي اليومي", "الرصيد ${Money.format(balance)} ر.ي", onBack)
        Column(Modifier.padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("الرصيد", Money.compact(balance), modifier = Modifier.weight(1f))
                StatCard("الهدف", Money.compact(targetValue), modifier = Modifier.weight(1f), accent = t.secondary)
            }
            Spacer(Modifier.height(10.dp))
            LabeledChoices("الطريقة", listOf("ثابت (مبلغ)", "متغيّر (نسبة)"), modeIndex) { modeIndex = it }
            Spacer(Modifier.height(10.dp))
            if (modeIndex == 0) {
                QatTextField("الهدف بالريال", target, { target = it.filter { c -> c.isDigit() } }, numeric = true)
            } else {
                QatTextField("النسبة من ربح اليوم %", percent, { percent = it.filter { c -> c.isDigit() }.take(2) }, numeric = true)
                Spacer(Modifier.height(6.dp))
                NoteBox("مثال: ربح اليوم 40,000 ر.ي ونسبة ${percent}% → يُضاف ${Money.format((40_000L * (percent.toIntOrNull() ?: 0)) / 100)} ر.ي للاحتياطي إن كان ناقصاً.")
            }
            msg?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFF2E9E63)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = targetValue > 0) {
                scope.launch {
                    container.settings.setReserve(
                        if (modeIndex == 0) ReserveMode.FIXED else ReserveMode.VARIABLE,
                        targetValue
                    )
                    container.settings.set(
                        ye.qatledger.data.repository.SettingsKeys.RESERVE_VARIABLE_PERCENT,
                        (percent.toIntOrNull() ?: 10).toString()
                    )
                    msg = "تم الحفظ"
                }
            }
            Spacer(Modifier.height(12.dp))
            NoteBox("الاحتياطي يُكمَّل تلقائياً عند إقفال كل يوم من صافي ربح اليوم فقط، ولا يُخصم منه شيء لتغطية خسارة.")
        }
    }
}
