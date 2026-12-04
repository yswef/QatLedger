package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.Labels
import ye.qatledger.domain.model.ProfitPeriod
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * فترة توزيع الأرباح: موحّدة للشركاء الثلاثة.
 * الأرباح تُقيَّد يومياً في أرصدة الشركاء، لكنها لا تصبح «متاحة للسحب»
 * إلا عند نهاية الفترة المختارة — يظهر ذلك في ملف كل شريك.
 */
@Composable
fun PeriodScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val current = settings?.profitPeriod ?: ProfitPeriod.DAILY
    val options = listOf(ProfitPeriod.DAILY, ProfitPeriod.WEEKLY, ProfitPeriod.SEMI_MONTHLY, ProfitPeriod.MONTHLY)

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        SubScreenHeader("فترة توزيع الأرباح", Labels.profitPeriod[current], onBack)
        Column(Modifier.padding(14.dp)) {
            NoteBox("الأرباح تُقيَّد في رصيد كل شريك يومياً عند الإقفال. «الاستحقاق» يعني متى يصبح الربح متاحاً للسحب.")
            Spacer(Modifier.height(12.dp))
            options.forEach { p ->
                val selected = p == current
                LedgerRow(
                    title = Labels.profitPeriod[p] ?: p.name,
                    subtitle = when (p) {
                        ProfitPeriod.DAILY -> "يستحق كل يوم عند الإقفال — الأرصدة متاحة دائماً"
                        ProfitPeriod.WEEKLY -> "يستحق نهاية الأسبوع (${DateUtils.weekdayAr(DateUtils.periodEnd(DateUtils.today(), p))})"
                        ProfitPeriod.SEMI_MONTHLY -> "يستحق 15 أو آخر الشهر"
                        ProfitPeriod.MONTHLY -> "يستحق آخر يوم في الشهر"
                    },
                    value = if (selected) "مختار" else null,
                    valueColor = if (selected) t.primary else null,
                    showChevron = !selected,
                    onClick = if (selected) null else ({
                        scope.launch {
                            container.settings.setProfitPeriod(p)
                            container.audit.log(
                                entity = "settings", entityId = 0,
                                action = ye.qatledger.domain.model.AuditAction.UPDATE,
                                after = "فترة التوزيع: ${Labels.profitPeriod[p]}"
                            )
                        }
                    })
                )
            }
        }
    }
}
