package ye.qatledger.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.Labels
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * إحصاء الأسواق:
 *  • لكل سوق: عدد الأيام، إجمالي المبيعات، متوسط اليوم، أفضل يوم.
 *  • جدول «أيام الأسبوع × السوق»: أي يوم يقوّي أي سوق (الخميس في سوق، السبت في آخر…).
 */
@Composable
fun MarketStatsScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val markets by container.database.marketDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val closures by container.database.closureDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val named = closures.filter { !it.marketName.isNullOrBlank() || it.marketId != null }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("إحصاء الأسواق", "${named.size} يوم مسجَّل بسوق", onBack)
        Column(Modifier.padding(14.dp)) {
            if (named.isEmpty()) {
                EmptyState("لا توجد أيام مرتبطة بسوق", "حدّد السوق عند إقفال اليوم لتظهر الإحصاءات")
                return@Column
            }

            val grouped = named.groupBy { it.marketName ?: "غير محدد" }
            grouped.forEach { (market, days) ->
                val sales = days.sumOf { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal }
                val net = days.sumOf { it.netProfit }
                val best = days.maxByOrNull { it.netProfit }
                SectionHeader(market, "${days.size} يوم")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("المبيعات", Money.compact(sales), modifier = Modifier.weight(1f))
                    StatCard("صافي الربح", Money.compact(net), modifier = Modifier.weight(1f),
                        accent = if (net >= 0) Color(0xFF2E9E63) else Color(0xFFD93036))
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
                ) {
                    DetailRow("متوسط المبيعات/يوم", Money.format(sales / days.size) + " ر.ي")
                    DetailRow("متوسط الربح/يوم", Money.format(net / days.size) + " ر.ي")
                    best?.let {
                        DetailRow("أفضل يوم", DateUtils.arabicFull(it.closeDate) + " · " + Money.format(it.netProfit) + " ر.ي")
                    }
                }

                // أيام الأسبوع
                Spacer(Modifier.height(8.dp))
                Text("أقوى أيام هذا السوق", style = MaterialTheme.typography.labelMedium, color = t.muted)
                val byWeekday = days.groupBy { DateUtils.toDate(it.closeDate).dayOfWeek.value }
                    .mapValues { (_, v) -> v.sumOf { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal } }
                    .toList().sortedByDescending { it.second }
                val max = byWeekday.maxOfOrNull { it.second } ?: 1
                byWeekday.take(4).forEach { (dow, value) ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(Labels.weekdays[dow] ?: "", fontSize = 11.sp, color = t.text, modifier = Modifier.width(56.dp))
                        Box(
                            Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(50))
                                .background(t.border.copy(alpha = 0.2f))
                        ) {
                            Box(
                                Modifier.fillMaxWidth((value.toFloat() / max).coerceIn(0.05f, 1f))
                                    .fillMaxHeight().clip(RoundedCornerShape(50)).background(t.accentBrush)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(Money.compact(value), fontSize = 10.sp, color = t.primary, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            SectionHeader("مقارنة أسبوعية بين الأسواق")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.5f else 1f)).padding(10.dp)
            ) {
                Text(
                    "لكل سوق يومه الأقوى. قارن قبل أن تقرر أي سوق تنزل غداً.",
                    style = MaterialTheme.typography.labelSmall, color = t.muted
                )
                Spacer(Modifier.height(6.dp))
                grouped.forEach { (market, days) ->
                    val byWeekday = days.groupBy { DateUtils.toDate(it.closeDate).dayOfWeek.value }
                        .mapValues { (_, v) -> v.sumOf { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal } }
                    val top = byWeekday.maxByOrNull { it.value }
                    top?.let { (dow, value) ->
                        DetailRow(market, "أقوى يوم: ${Labels.weekdays[dow]} — ${Money.compact(value)}")
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
