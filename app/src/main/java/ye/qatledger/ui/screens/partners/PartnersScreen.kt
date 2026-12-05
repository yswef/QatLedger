package ye.qatledger.ui.screens.partners

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.data.repository.PartnerCard
import ye.qatledger.ui.components.AvatarCircle
import ye.qatledger.ui.components.EmptyState
import ye.qatledger.ui.components.Hairline
import ye.qatledger.ui.components.LedgerRow
import ye.qatledger.ui.components.SectionHeader
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * الشركاء: بطاقة لكل شريك برأسماله وأرباحه ومسحوباته،
 * وبطاقة رابعة لملف الشركة ككل + عقد الشراكة.
 * الضغط على شريك يفتح تفاصيله (المرحلة 2).
 */
@Composable
fun PartnersScreen(container: AppContainer) {
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val totalCapital by container.partners.observeTotalCapital().collectAsStateWithLifecycle(initialValue = 0L)
    val t = LocalThemeTokens.current
    var openId by remember { mutableStateOf<Long?>(null) }
    var showCompany by remember { mutableStateOf(false) }
    var showContract by remember { mutableStateOf(false) }
    var showAllContribs by remember { mutableStateOf(false) }
    var showMarkets by remember { mutableStateOf(false) }
    if (showAllContribs) {
        ye.qatledger.ui.screens.partners.ContributionsScreen(container, onBack = { showAllContribs = false })
        return
    }
    if (showMarkets) {
        ye.qatledger.ui.screens.markets.MarketsScreen(container, onBack = { showMarkets = false })
        return
    }

    openId?.let { id ->
        PartnerDetailScreen(container, id, onBack = { openId = null })
        return
    }
    if (showCompany) {
        CompanyProfileScreen(container, onBack = { showCompany = false })
        return
    }
    if (showContract) {
        ContractScreen(container, onBack = { showContract = false })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("الشركاء", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text(
            "التوزيع متساوٍ دائماً بين الثلاثة — النسبة تُحسب من أوزان المساهمة",
            style = MaterialTheme.typography.bodySmall, color = t.muted
        )

        SectionHeader("حسابات الشركاء", "${cards.size} شركاء")
        if (cards.isEmpty()) {
            EmptyState("لا توجد بيانات شركاء بعد", "ستظهر تلقائياً بعد تهيئة القاعدة")
        }
        val totalWeight = cards.sumOf { it.partner.shareWeight }.takeIf { it > 0 } ?: 3.0
        cards.forEach { card ->
            PartnerRow(card, totalWeight) { openId = card.partner.id }
        }

        SectionHeader("الشركة", "ملف الشركة والعقد")
        LedgerRow(
            title = "ملف الشركة ككل",
            subtitle = "مجاميع الشركاء + التقرير العام",
            value = Money.compact(totalCapital),
            leading = { AvatarCircle("🏢", "#2F7D5A") },
            onClick = { showCompany = true }
        )
        LedgerRow(
            title = "مساهمات الشركاء",
            subtitle = "تطبيق، أصول، معدات، جهد — بالقيمة إن عُرفت",
            leading = { AvatarCircle("🎁", "#0E7490") },
            onClick = { showAllContribs = true }
        )
        LedgerRow(
            title = "الأسواق",
            subtitle = "سوق كل يوم + إحصاءاته حسب أيام الأسبوع",
            leading = { AvatarCircle("🏬", "#7C3AED") },
            onClick = { showMarkets = true }
        )
        LedgerRow(
            title = "عقد الشراكة",
            subtitle = "يُولَّد من بيانات الشركاء · تنظيمي وليس بديلاً عن محامٍ",
            leading = { AvatarCircle("⚖", "#B45309") },
            onClick = { showContract = true }
        )

        Spacer(Modifier.height(10.dp))
        Text(
            "بند الانسحاب يُطبَّق آلياً: نصف رأس المال بشرط عدم الإضرار بالمشروع، والمحاسب وحده يقرر وجود الأزمة.",
            style = MaterialTheme.typography.labelSmall, color = t.muted
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun PartnerRow(card: PartnerCard, totalWeight: Double, onClick: () -> Unit) {
    val t = LocalThemeTokens.current
    val percent = (card.partner.shareWeight / totalWeight * 100)
    val percentText = String.format("%.1f", percent) + "%"

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        LedgerRow(
            title = card.partner.fullName,
            subtitle = "${card.partner.shortName} · نسبة المساهمة $percentText",
            value = Money.compact(card.balance),
            valueColor = if (card.balance >= 0) t.text else Color(0xFFD93036),
            leading = { AvatarCircle(card.partner.shortName, card.partner.avatarColor) },
            onClick = onClick
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 46.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniStat("رأس المال", card.capital, t.muted, Modifier.weight(1f))
            MiniStat("الأرباح", card.profit, Color(0xFF2E9E63), Modifier.weight(1f))
            MiniStat("المسحوبات", card.drawn, Color(0xFFD93036), Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Long, color: Color, modifier: Modifier = Modifier) {
    val t = LocalThemeTokens.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("$label ", style = MaterialTheme.typography.labelSmall, color = t.muted)
        Text(
            Money.compact(value),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}
