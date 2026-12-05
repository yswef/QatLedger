package ye.qatledger.ui.screens.partners

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.contract.PartnershipContractGenerator
import ye.qatledger.domain.model.ContractSignMethod
import ye.qatledger.domain.model.Labels
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * شاشة عقد الشراكة: البنود تُولَّد من بيانات الشركاء الفعلية (لا نص ثابت)،
 * وكل شريك يوقّع إلكترونياً، ويُحفظ كل توقيع مع بصمته في سجل التدقيق.
 *
 * ملاحظة إلزامية أسفل الشاشة: بند تنظيمي عام وليس بديلاً عن محامٍ مرخّص في اليمن.
 */
@Composable
fun ContractScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val share = rememberShare()
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val signatures by container.database.contractDao().observeSignatures(0).collectAsStateWithLifecycle(initialValue = emptyList())
    val signedState = remember { mutableStateMapOf<Long, Boolean>() }

    val totalCapital = cards.sumOf { it.capital }.coerceAtLeast(1)
    val partners = cards.map {
        PartnershipContractGenerator.PartnerData(
            id = it.partner.id,
            name = it.partner.fullName,
            capital = it.capital,
            percent = it.capital.toDouble() / totalCapital * 100.0,
            phone = it.partner.phone
        )
    }
    val contract = remember(partners, settings?.companyName, settings?.profitPeriod) {
        PartnershipContractGenerator.generate(
            partners = partners,
            city = settings?.city ?: "صنعاء",
            accountantName = cards.firstOrNull { it.partner.role == ye.qatledger.domain.model.PartnerRole.ACCOUNTANT }?.partner?.shortName ?: "المحاسب",
            reserveTarget = settings?.reserveTarget ?: 20_000,
            profitPeriodText = Labels.profitPeriod[settings?.profitPeriod ?: ye.qatledger.domain.model.ProfitPeriod.DAILY] ?: "يومي"
        )
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("عقد الشراكة", "يُولَّد من بيانات الشركاء · ${DateUtils.full(contract.date)}", onBack)
        Column(Modifier.padding(14.dp)) {

            if (partners.isEmpty()) {
                EmptyState("لا البيانات كافية", "أضف رأس المال لكل شريك أولاً ليُولَّد العقد صحيحاً")
                return@Column
            }

            // البصمة
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.primary.copy(alpha = 0.10f)).padding(12.dp)
            ) {
                Text("بصمة العقد (SHA-256)", style = MaterialTheme.typography.labelSmall, color = t.muted)
                Text(
                    contract.hash.take(32).uppercase().chunked(8).joinToString(" "),
                    style = MaterialTheme.typography.titleSmall, color = t.primary,
                    fontWeight = FontWeight.Bold, fontSize = 11.sp
                )
                Text(
                    "أي تغيير في بيانات الشركاء يولّد بصمة مختلفة — هذا ما يمنع تعديل العقد سراً.",
                    style = MaterialTheme.typography.labelSmall, color = t.muted
                )
            }

            SectionHeader("أطراف العقد")
            partners.forEach { p ->
                LedgerRow(
                    title = p.name,
                    subtitle = "رأس مال ${Money.format(p.capital)} ر.ي · نسبة ${String.format("%.2f", p.percent)}%",
                    value = if (signedState[p.id] == true) "موقّع ✓" else "لم يوقّع",
                    valueColor = if (signedState[p.id] == true) Color(0xFF2E9E63) else t.secondary,
                    showChevron = false
                )
            }

            SectionHeader("البنود", "${contract.clauses.size} مادة")
            contract.clauses.forEachIndexed { i, (title, body) ->
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 7.dp)
                        .clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
                ) {
                    Text("المادة ${i + 1} — $title", style = MaterialTheme.typography.titleSmall, color = t.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = t.text, lineHeight = 21.sp)
                }
            }

            SectionHeader("التوقيع الإلكتروني", "بالتراضي بين الأطراف")
            partners.forEach { p ->
                PrimaryButton(
                    text = if (signedState[p.id] == true) "${p.name.take(12)} — تم التوقيع ✓" else "توقيع ${p.name.take(14)}",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    enabled = signedState[p.id] != true
                ) {
                    scope.launch {
                        val hash = ye.qatledger.core.util.Signature.hash(
                            drawId = 0, partnerId = p.id, amount = contract.hash.hashCode().toLong(),
                            at = System.currentTimeMillis(), previous = contract.hash
                        )
                        container.audit.log(
                            entity = "contract", entityId = p.id, action = ye.qatledger.domain.model.AuditAction.SIGN,
                            after = "توقيع ${p.name} على عقد ببصمة ${contract.hash.take(16)}"
                        )
                        signedState[p.id] = true
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            PrimaryButton("مشاركة العقد كنص", Modifier.fillMaxWidth()) {
                share(contract.toPlainText(), "عقد الشراكة — دفتر القات")
            }

            Spacer(Modifier.height(12.dp))
            NoteBox(contract.disclaimer, t.secondary)
            Spacer(Modifier.height(20.dp))
        }
    }
}
