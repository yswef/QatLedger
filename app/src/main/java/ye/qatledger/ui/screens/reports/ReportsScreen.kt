package ye.qatledger.ui.screens.reports

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.ProfitPeriod
import ye.qatledger.domain.report.ReportBuilders
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * التقارير:
 *  • تقرير فترة (يوم/أسبوع/نصف شهر/شهر) من لقطات الإقفال.
 *  • تقرير مشتريات لكل رعوي.
 *  • تقرير لكل شريك.
 *  • رسم مقارنة أداء بين الفترات.
 *  • تصدير/مشاركة نصية (وCSV للمشتريات) بدون إنترنت.
 */
@Composable
fun ReportsScreen(container: AppContainer) {
    val t = LocalThemeTokens.current
    val share = rememberShare()
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)

    var periodIndex by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) } // 0 فترة · 1 مشتريات · 2 شركاء
    var showMarkets by remember { mutableStateOf(false) }
    if (showMarkets) {
        MarketStatsScreen(container, onBack = { showMarkets = false })
        return
    }
    val period = listOf(ProfitPeriod.DAILY, ProfitPeriod.WEEKLY, ProfitPeriod.SEMI_MONTHLY, ProfitPeriod.MONTHLY)[periodIndex]

    val range = container.reports.rangeFor(period)
    val summary by container.reports.observeSummary(range.from, range.to)
        .collectAsStateWithLifecycle(initialValue = null)
    val closures by container.reports.observeClosures(range.from, range.to)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val purchaseLines by container.reports.observePurchaseLines(range.from, range.to)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val partnerLines by container.reports.observePartnerLines().collectAsStateWithLifecycle(initialValue = emptyList())
    val comparison by container.reports.observeComparison(period)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val sar = settings?.sarRate ?: 140
    val usd = settings?.usdRate ?: 530

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("التقارير", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("داخلية للمتابعة · تُبنى من لقطات الإقفال المسجّلة", style = MaterialTheme.typography.bodySmall, color = t.muted)

        Spacer(Modifier.height(10.dp))
        LabeledChoices("الفترة", listOf("يومي", "أسبوعي", "نصف شهري", "شهري"), periodIndex) { periodIndex = it }
        Spacer(Modifier.height(6.dp))
        Text(range.label, style = MaterialTheme.typography.labelMedium, color = t.primary, fontWeight = FontWeight.SemiBold)

        Spacer(Modifier.height(10.dp))
        LabeledChoices("نوع التقرير", listOf("الفترة والأداء", "المشتريات", "الشركاء"), tab) { tab = it }

        val s = summary
        if (tab == 0) {
            SectionHeader("ملخّص الفترة", "${s?.daysClosed ?: 0} يوم مقفل")
            if (s == null || s.daysClosed == 0) {
                EmptyState("لا أيام مقفلة في هذه الفترة", "أقفل يوماً من شاشة اليومية ليظهر هنا")
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("صافي الربح", Money.compact(s.netProfit), modifier = Modifier.weight(1f),
                        accent = if (s.netProfit >= 0) Color(0xFF2E9E63) else Color(0xFFD93036))
                    StatCard("المبيعات", Money.compact(s.salesTotal), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("المشتريات", Money.compact(s.purchasesTotal), modifier = Modifier.weight(1f), accent = t.secondary)
                    StatCard("متوسط يومي", Money.compact(s.avgDailyProfit), modifier = Modifier.weight(1f), compact = true)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("بالعملات", style = MaterialTheme.typography.labelSmall, color = t.muted)
                    Text(
                        "${Money.format(s.netProfit / sar.coerceAtLeast(1))} ر.س · ${String.format("%.1f", s.netProfit / usd.coerceAtLeast(1).toDouble())} $",
                        style = MaterialTheme.typography.labelMedium, color = t.primary, fontWeight = FontWeight.Bold
                    )
                }

                SectionHeader("مقارنة الأداء", ReportBuilders.periodName(period))
                ComparisonChart(comparison.map { it.first to it.second })

                SectionHeader("أيام الفترة", "${closures.size}")
                closures.takeLast(20).reversed().forEach { c ->
                    LedgerRow(
                        title = DateUtils.arabicFull(c.closeDate),
                        subtitle = "مبيعات ${Money.compact(c.cashSalesTotal + c.walletSalesTotal + c.creditSalesTotal)} · احتياط +${Money.compact(c.reserveTopup)}",
                        value = Money.compact(c.netProfit),
                        valueColor = if (c.netProfit >= 0) Color(0xFF2E9E63) else Color(0xFFD93036),
                        showChevron = false
                    )
                }
            }
        }

        if (tab == 1) {
            SectionHeader("تقرير المشتريات", "${purchaseLines.size} فاتورة")
            if (purchaseLines.isEmpty()) EmptyState("لا مشتريات في هذه الفترة")
            val grouped = purchaseLines.groupBy { it.supplier }
            grouped.forEach { (supplier, rows) ->
                val q = rows.sumOf { it.qalagi }
                val amount = rows.sumOf { it.amount }
                LedgerRow(
                    title = supplier,
                    subtitle = "$q علاقي · ${rows.size} فاتورة",
                    value = Money.compact(amount),
                    showChevron = false
                )
            }
            if (purchaseLines.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                NoteBox(
                    "إجمالي ${purchaseLines.sumOf { it.qalagi }} علاقي بمبلغ " +
                        Money.format(purchaseLines.sumOf { it.amount }) + " ر.ي"
                )
            }
        }

        if (tab == 2) {
            SectionHeader("تقرير الشركاء")
            partnerLines.forEach { p ->
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(11.dp)
                ) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("رأس مال ${Money.compact(p.capital)}", fontSize = 11.sp, color = t.muted)
                        Text("أرباح ${Money.compact(p.profit)}", fontSize = 11.sp, color = Color(0xFF2E9E63))
                        Text("مسحوب ${Money.compact(p.drawn)}", fontSize = 11.sp, color = Color(0xFFD93036))
                        Text("رصيد ${Money.compact(p.balance)}", fontSize = 11.sp, color = t.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ── التصدير ──────────────────────────────────────────
        Spacer(Modifier.height(14.dp))
        SectionHeader("إحصاءات الأسواق")
        SecondaryButton("🏬 الأسواق وأيام الأسبوع", Modifier.fillMaxWidth()) { showMarkets = true }
        Spacer(Modifier.height(6.dp))

        SectionHeader("تصدير ومشاركة")
        val periodText = summary?.let {
            ReportBuilders.periodReport(it, partnerLines, sar, usd, range.label)
        } ?: "لا بيانات لهذه الفترة"

        PrimaryButton("مشاركة تقرير الفترة", Modifier.fillMaxWidth()) {
            share(periodText, "تقرير ${range.label}")
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("CSV المشتريات", Modifier.weight(1f)) {
                val csv = buildString {
                    appendLine("المورد,عدد العلاقي,المبلغ")
                    purchaseLines.groupBy { it.supplier }.forEach { (supplier, rows) ->
                        appendLine("$supplier,${rows.sumOf { it.qalagi }},${rows.sumOf { it.amount }}")
                    }
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_TEXT, csv)
                    putExtra(Intent.EXTRA_SUBJECT, "مشتريات ${range.label}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "مشاركة CSV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            SecondaryButton("CSV الشركاء", Modifier.weight(1f)) {
                val csv = buildString {
                    appendLine("الشريك,رأس المال,الأرباح,المسحوبات,الرصيد")
                    partnerLines.forEach { appendLine("${it.name},${it.capital},${it.profit},${it.drawn},${it.balance}") }
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_TEXT, csv)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "مشاركة CSV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        Spacer(Modifier.height(14.dp))
        NoteBox("التقارير للمتابعة الداخلية فقط. لا تحتوي أي إرسال تلقائي — المشاركة تتم بضغطتك عبر أي تطبيق على جهازك.")
        Spacer(Modifier.height(20.dp))
    }
}

/** رسم أعمدة للمقارنة — بلا مكتبات خارجية */
@Composable
private fun ComparisonChart(data: List<Pair<String, Long>>) {
    val t = LocalThemeTokens.current
    val maxAbs = (data.maxOfOrNull { kotlin.math.abs(it.second) } ?: 1L).coerceAtLeast(1)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
            .background(t.surface.copy(alpha = if (t.usesGlass) 0.5f else 1f)).padding(12.dp)
    ) {
        if (data.all { it.second == 0L }) {
            Text("لا بيانات كافية للمقارنة بعد", style = MaterialTheme.typography.labelMedium, color = t.muted)
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().height(110.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            data.forEach { (label, value) ->
                val ratio = (kotlin.math.abs(value).toFloat() / maxAbs).coerceIn(0.02f, 1f)
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (value != 0L) {
                        Text(Money.compact(value), fontSize = 8.sp, color = if (value >= 0) t.muted else Color(0xFFD93036))
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier.fillMaxWidth(0.7f).fillMaxHeight(ratio * 0.8f)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(
                                if (value >= 0) t.accentBrush
                                else androidx.compose.ui.graphics.SolidColor(Color(0xFFD93036).copy(alpha = 0.75f))
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            data.forEach { (label, _) ->
                Text(
                    label, modifier = Modifier.weight(1f), fontSize = 9.sp, color = t.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
