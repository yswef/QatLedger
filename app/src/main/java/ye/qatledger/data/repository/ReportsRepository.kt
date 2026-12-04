package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.DailyClosureEntity
import ye.qatledger.data.local.entity.PurchaseEntity
import ye.qatledger.domain.model.ProfitPeriod
import ye.qatledger.domain.report.PartnerLine
import ye.qatledger.domain.report.PeriodSummary
import ye.qatledger.domain.report.PurchaseLine

/**
 * مستودع التقارير: يجمع من لقطات الإقفال (مصدر الحقيقة التاريخي)
 * + المشتريات + أرصدة الشركاء، ويقدّم فترات جاهزة (يوم/أسبوع/نصف شهر/شهر).
 */
class ReportsRepository(private val db: QatDatabase, private val partners: PartnerRepository) {

    data class Range(val from: Long, val to: Long, val label: String)

    fun rangeFor(period: ProfitPeriod, anchor: Long = DateUtils.today()): Range {
        val from = DateUtils.periodStart(anchor, period)
        val to = DateUtils.periodEnd(anchor, period)
        val label = when (period) {
            ProfitPeriod.DAILY -> DateUtils.arabicFull(anchor)
            ProfitPeriod.WEEKLY -> "الأسبوع ${DateUtils.full(from)} — ${DateUtils.full(to)}"
            ProfitPeriod.SEMI_MONTHLY -> "نصف الشهر ${DateUtils.full(from)} — ${DateUtils.full(to)}"
            ProfitPeriod.MONTHLY -> DateUtils.monthAr(DateUtils.toDate(from)) + " ${DateUtils.toDate(from).year}"
        }
        return Range(from, to, label)
    }

    fun observeClosures(from: Long, to: Long): Flow<List<DailyClosureEntity>> =
        db.closureDao().observeRange(from, to)

    /** ملخّص الفترة من لقطات الإقفال */
    fun observeSummary(from: Long, to: Long): Flow<PeriodSummary> =
        db.closureDao().observeRange(from, to).map { closures ->
            val days = closures.size
            val net = closures.sumOf { it.netProfit }
            PeriodSummary(
                from = from, to = to,
                salesTotal = closures.sumOf { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal },
                purchasesTotal = closures.sumOf { it.purchasesTotal },
                expensesTotal = closures.sumOf { it.expensesTotal },
                reserveTotal = closures.sumOf { it.reserveTopup },
                netProfit = net,
                daysClosed = days,
                avgDailyProfit = if (days > 0) net / days else 0
            )
        }

    /** صفوف المشتريات للفترة (اسم مورد + عدد + مبلغ) */
    fun observePurchaseLines(from: Long, to: Long): Flow<List<PurchaseLine>> =
        combine(
            db.purchaseDao().observeRange(from, to),
            db.supplierDao().observeAll()
        ) { purchases: List<PurchaseEntity>, suppliers ->
            val names = suppliers.associate { it.id to it.name }
            purchases.map { PurchaseLine(names[it.supplierId] ?: "مورد", it.qalagiTotal, it.totalAmount) }
        }

    fun observePartnerLines(): Flow<List<PartnerLine>> =
        partners.observeCards().map { cards ->
            cards.map {
                PartnerLine(
                    name = it.partner.fullName,
                    capital = it.capital,
                    profit = it.profit,
                    drawn = it.drawn,
                    balance = it.balance
                )
            }
        }

    /** مقارنة الأداء: آخر N فترة (لأيام/أسابيع/أشهر) */
    fun observeComparison(period: ProfitPeriod, count: Int = 6, anchor: Long = DateUtils.today()): Flow<List<Pair<String, Long>>> =
        db.closureDao().observeAll().map { all ->
            (count - 1 downTo 0).map { offset ->
                val day = when (period) {
                    ProfitPeriod.DAILY -> anchor - offset
                    ProfitPeriod.WEEKLY -> anchor - offset * 7L
                    ProfitPeriod.MONTHLY -> anchor - offset * 30L
                    ProfitPeriod.SEMI_MONTHLY -> anchor - offset * 15L
                }
                val range = rangeFor(period, day)
                val total = all.filter { it.closeDate in range.from..range.to }.sumOf { it.netProfit }
                val label = when (period) {
                    ProfitPeriod.DAILY -> DateUtils.weekdayShort(range.from)
                    ProfitPeriod.WEEKLY -> "أ${offset + 1}"
                    ProfitPeriod.SEMI_MONTHLY -> "ن${offset + 1}"
                    ProfitPeriod.MONTHLY -> DateUtils.monthAr(DateUtils.toDate(range.from)).take(3)
                }
                label to total
            }
        }
}
