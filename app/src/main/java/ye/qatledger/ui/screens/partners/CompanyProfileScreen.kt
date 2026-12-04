package ye.qatledger.ui.screens.partners

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.DebtDirection
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * ملف الشركة ككل: مجاميع الشركاء + الوضع المالي العام، ومن هنا يُولَّد التقرير العام.
 */
@Composable
fun CompanyProfileScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val share = rememberShare()
    val scope = rememberCoroutineScope()
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val totalCapital by container.partners.observeTotalCapital().collectAsStateWithLifecycle(initialValue = 0L)
    val receivables by container.database.debtDao().observeOutstanding(DebtDirection.RECEIVABLE).collectAsStateWithLifecycle(initialValue = 0L)
    val payables by container.database.debtDao().observeOutstanding(DebtDirection.PAYABLE).collectAsStateWithLifecycle(initialValue = 0L)
    val wallets by container.database.paymentDao().observeAllBalances().collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var showCrisis by remember { mutableStateOf(false) }
    val closures by container.database.closureDao().observeRecent().collectAsStateWithLifecycle(initialValue = emptyList())

    val crisis = settings?.crisisMode == true
    val totalBalance = cards.sumOf { it.balance }
    val totalProfit = cards.sumOf { it.profit }
    val totalDrawn = cards.sumOf { it.drawn }
    val liquidity = wallets.sumOf { it.balance }
    val lossDays = remember(closures) {
        ye.qatledger.domain.calc.CrisisEvaluator.consecutiveLossDays(closures.map { it.netProfit })
    }
    val crisisIndicator = remember(liquidity, payables, lossDays, settings?.reserveBalance, settings?.reserveTarget) {
        ye.qatledger.domain.calc.CrisisEvaluator.evaluate(
            ye.qatledger.domain.calc.CrisisEvaluator.Indicators(
                liquidity = liquidity,
                liabilities = payables,
                consecutiveLossDays = lossDays,
                reserveBalance = settings?.reserveBalance ?: 0,
                reserveTarget = settings?.reserveTarget ?: 0
            )
        )
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader(settings?.companyName ?: "ملف الشركة", "مجاميع الشركاء والتقرير العام", onBack)
        Column(Modifier.padding(14.dp)) {

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("رأس المال", Money.compact(totalCapital), modifier = Modifier.weight(1f))
                StatCard("الأرباح المتراكمة", Money.compact(totalProfit), modifier = Modifier.weight(1f), accent = Color(0xFF2E9E63))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("المسحوبات", Money.compact(totalDrawn), modifier = Modifier.weight(1f), accent = Color(0xFFD93036))
                StatCard("السيولة", Money.compact(liquidity), modifier = Modifier.weight(1f), caption = "كاش + محافظ")
            }

            SectionHeader("الوضع العام")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
            ) {
                DetailRow("إجمالي أرصدة الشركاء", Money.format(totalBalance) + " ر.ي")
                DetailRow("ديون لنا", Money.format(receivables) + " ر.ي", valueColor = Color(0xFF2E9E63))
                DetailRow("ديون علينا", Money.format(payables) + " ر.ي", valueColor = Color(0xFFD93036))
                DetailRow("الاحتياطي", "${Money.format(settings?.reserveBalance ?: 0)} / ${Money.format(settings?.reserveTarget ?: 0)} ر.ي")
                DetailRow(
                    "صافي المركز", Money.format(liquidity + receivables - payables) + " ر.ي", emphasis = true
                )
            }

            // ── مؤشرات الأزمة + المفتاح اليدوي (قرار المحاسب وحده) ──
            SectionHeader("حالة المشروع", if (crisis) "وضع الأزمة مفعّل" else "طبيعي")
            val indicator = crisisIndicator
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(
                        if (crisis) Color(0xFFD93036).copy(alpha = 0.10f)
                        else t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)
                    ).padding(12.dp)
            ) {
                DetailRow("السيولة", Money.format(liquidity) + " ر.ي")
                DetailRow("الالتزامات", Money.format(payables) + " ر.ي", valueColor = Color(0xFFD93036))
                DetailRow("الاحتياطي مقابل الهدف", "${Money.format(settings?.reserveBalance ?: 0)} / ${Money.format(settings?.reserveTarget ?: 0)}")
                DetailRow("أيام خسارة متتالية", "${indicator.consecutiveLossDays} يوم")
                if (indicator.reasons.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    indicator.reasons.forEach {
                        Text("• $it", style = MaterialTheme.typography.labelSmall, color = t.muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (indicator.suggestedCrisis) "المؤشرات تُشير إلى أزمة — القرار بيدك وحدك."
                    else "المؤشرات لا تُشير إلى أزمة حالياً.",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (indicator.suggestedCrisis) Color(0xFFD93036) else Color(0xFF2E9E63),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    if (crisis) "إلغاء وضع الأزمة" else "تفعيل وضع الأزمة",
                    Modifier.fillMaxWidth()
                ) { showCrisis = true }
                if (crisis && (settings?.crisisReason ?: "").isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("السبب المسجَّل: ${settings?.crisisReason}", style = MaterialTheme.typography.labelSmall, color = t.muted)
                }
            }
            Spacer(Modifier.height(8.dp))
            NoteBox("وضع الأزمة يوقف دفع الانسحاب (50% من رأس المال) نهائياً حتى التعافي، ويُسجَّل قرارك بسببه في سجل التدقيق. القرار لك وحدك بصفتك المحاسب.")

            SectionHeader("حصة كل شريك")
            cards.forEach { c ->
                LedgerRow(
                    title = c.partner.shortName,
                    subtitle = "رأس مال ${Money.compact(c.capital)} · مسحوب ${Money.compact(c.drawn)}",
                    value = Money.compact(c.balance),
                    showChevron = false
                )
            }

            SectionHeader("أيام مقفلة", "${closures.size}")
            if (closures.isEmpty()) EmptyState("لم يُقفل أي يوم بعد")
            closures.take(10).forEach { c ->
                LedgerRow(
                    title = DateUtils.arabicFull(c.closeDate),
                    subtitle = "مبيعات ${Money.compact(c.cashSalesTotal + c.walletSalesTotal + c.creditSalesTotal)} · احتياط +${Money.compact(c.reserveTopup)}",
                    value = Money.compact(c.netProfit),
                    valueColor = if (c.netProfit >= 0) Color(0xFF2E9E63) else Color(0xFFD93036),
                    showChevron = false
                )
            }

            Spacer(Modifier.height(14.dp))
            PrimaryButton("توليد ومشاركة التقرير العام", Modifier.fillMaxWidth()) {
                val sb = StringBuilder()
                sb.appendLine("🏢 ${settings?.companyName ?: "ملف الشركة"}")
                sb.appendLine("📅 ${DateUtils.arabicFull(DateUtils.today())}")
                sb.appendLine("━━━━━━━━━━━━━━━━━━")
                sb.appendLine("رأس المال: ${Money.format(totalCapital)} ر.ي")
                sb.appendLine("الأرباح المتراكمة: ${Money.format(totalProfit)} ر.ي")
                sb.appendLine("المسحوبات: ${Money.format(totalDrawn)} ر.ي")
                sb.appendLine("السيولة: ${Money.format(liquidity)} ر.ي")
                sb.appendLine("ديون لنا: ${Money.format(receivables)} · علينا: ${Money.format(payables)}")
                sb.appendLine("الاحتياطي: ${Money.format(settings?.reserveBalance ?: 0)} ر.ي")
                sb.appendLine("━━━━━━━━━━━━━━━━━━")
                cards.forEach { c ->
                    sb.appendLine("${c.partner.shortName}: رصيد ${Money.format(c.balance)} · رأس مال ${Money.format(c.capital)} · مسحوب ${Money.format(c.drawn)}")
                }
                share(sb.toString(), "التقرير العام — دفتر القات")
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showCrisis) {
        CrisisDialog(
            enable = !crisis,
            onDismiss = { showCrisis = false },
            onConfirm = { reason ->
                scope.launch {
                    container.operations.setCrisisMode(!crisis, reason)
                    showCrisis = false
                }
            }
        )
    }
}

/** حوار وضع الأزمة — سبب إلزامي عند التفعيل، ويُسجَّل في سجل التدقيق */
@Composable
private fun CrisisDialog(enable: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val t = LocalThemeTokens.current
    var reason by remember {
        mutableStateOf(
            if (enable) "" else "تحسّن السيولة وتعافي المشروع"
        )
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text(
                if (enable) "تفعيل وضع الأزمة" else "إلغاء وضع الأزمة",
                style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            NoteBox(
                if (enable) "أثناء الأزمة: لا يُدفع أي انسحاب، وتُسجَّل طلبات المطالبة الكاملة كخيانة أمانة. القرار قرارك بصفتك المحاسب."
                else "سيعود الانسحاب ممكنياً بنسبة 50% من رأس المال + الأرباح المستحقة، شريطة ألا يضر بالمشروع."
            )
            Spacer(Modifier.height(10.dp))
            QatTextField(if (enable) "سبب القرار (إلزامي)" else "ملاحظة التعافي", reason, { reason = it })
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                if (enable) "تفعيل" else "إلغاء الأزمة",
                Modifier.fillMaxWidth(),
                enabled = !enable || reason.isNotBlank()
            ) { onConfirm(reason.ifBlank { "بدون سبب مسجَّل" }) }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("رجوع", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
