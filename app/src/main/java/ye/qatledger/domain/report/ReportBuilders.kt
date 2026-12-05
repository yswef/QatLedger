package ye.qatledger.domain.report

import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.ProfitPeriod

/**
 * بناء التقارير — نصوص جاهزة للمشاركة/التصدير.
 * دالة نقية: تأخذ أرقاماً وتعطي نصاً (لا Room، لا Compose) → قابلة للاختبار.
 */

data class PeriodSummary(
    val from: Long,
    val to: Long,
    val salesTotal: Long,
    val purchasesTotal: Long,
    val expensesTotal: Long,
    val reserveTotal: Long,
    val netProfit: Long,
    val daysClosed: Int,
    val avgDailyProfit: Long
)

data class PartnerLine(
    val name: String,
    val capital: Long,
    val profit: Long,
    val drawn: Long,
    val balance: Long
)

data class PurchaseLine(val supplier: String, val qalagi: Int, val amount: Long)

object ReportBuilders {

    fun periodReport(
        summary: PeriodSummary,
        partners: List<PartnerLine>,
        sarRate: Long,
        usdRate: Long,
        periodLabel: String
    ): String = buildString {
        appendLine("📊 تقرير الفترة — $periodLabel")
        appendLine("من ${DateUtils.full(summary.from)} إلى ${DateUtils.full(summary.to)}")
        appendLine("عدد الأيام المقفلة: ${summary.daysClosed}")
        appendLine("════════════════════════")
        appendLine("المبيعات: ${Money.format(summary.salesTotal)} ر.ي")
        appendLine("المشتريات: ${Money.format(summary.purchasesTotal)} ر.ي")
        appendLine("المصاريف: ${Money.format(summary.expensesTotal)} ر.ي")
        appendLine("الاحتياط المكوَّن: ${Money.format(summary.reserveTotal)} ر.ي")
        appendLine("صافي الربح: ${Money.format(summary.netProfit)} ر.ي")
        appendLine("متوسط الربح اليومي: ${Money.format(summary.avgDailyProfit)} ر.ي")
        appendLine("(≈ ${Money.format(summary.netProfit / sarRate.coerceAtLeast(1))} ر.س · ${String.format("%.1f", summary.netProfit / usdRate.coerceAtLeast(1).toDouble())} $)")
        appendLine("════════════════════════")
        appendLine("الشركاء:")
        partners.forEach {
            appendLine("• ${it.name}: رصيد ${Money.format(it.balance)} · أرباح ${Money.format(it.profit)} · مسحوب ${Money.format(it.drawn)}")
        }
        appendLine()
        appendLine("تقرير داخلي للمتابعة — دفتر القات")
    }

    fun purchasesReport(from: Long, to: Long, lines: List<PurchaseLine>): String = buildString {
        val totalQalagi = lines.sumOf { it.qalagi }
        val totalAmount = lines.sumOf { it.amount }
        appendLine("🧺 تقرير المشتريات")
        appendLine("من ${DateUtils.full(from)} إلى ${DateUtils.full(to)}")
        appendLine("════════════════════════")
        lines.groupBy { it.supplier }.forEach { (supplier, rows) ->
            val q = rows.sumOf { it.qalagi }
            val a = rows.sumOf { it.amount }
            appendLine("• $supplier: $q علاقي — ${Money.format(a)} ر.ي")
        }
        appendLine("════════════════════════")
        appendLine("الإجمالي: $totalQalagi علاقي — ${Money.format(totalAmount)} ر.ي")
        appendLine("متوسط سعر العلاقية: ${if (totalQalagi > 0) Money.format(totalAmount / totalQalagi) else "0"} ر.ي")
        appendLine("عدد الفواتير: ${lines.size}")
    }

    fun partnerReport(name: String, line: PartnerLine, from: Long, to: Long): String = buildString {
        appendLine("👤 تقرير الشريك: $name")
        appendLine("الفترة: ${DateUtils.full(from)} — ${DateUtils.full(to)}")
        appendLine("════════════════════════")
        appendLine("رأس المال: ${Money.format(line.capital)} ر.ي")
        appendLine("الأرباح المتراكمة: ${Money.format(line.profit)} ر.ي")
        appendLine("إجمالي المسحوبات: ${Money.format(line.drawn)} ر.ي")
        appendLine("الرصيد الحالي: ${Money.format(line.balance)} ر.ي")
        appendLine("════════════════════════")
        appendLine("تقرير داخلي — دفتر القات")
    }

    /** اختصار اسم الفترة للعرض */
    fun periodName(period: ProfitPeriod): String = when (period) {
        ProfitPeriod.DAILY -> "يومي"
        ProfitPeriod.WEEKLY -> "أسبوعي"
        ProfitPeriod.SEMI_MONTHLY -> "نصف شهري"
        ProfitPeriod.MONTHLY -> "شهري"
    }
}
