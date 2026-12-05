package ye.qatledger.domain.usecase

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.*
import ye.qatledger.data.repository.AuditRepository
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.data.repository.SettingsRepository
import ye.qatledger.domain.calc.ProfitCalculator
import ye.qatledger.domain.model.*

/**
 * إقفال اليوم — أهم عملية في التطبيق.
 *
 * الخطوات (كلها داخل معاملة واحدة، فإما تنجح كلها أو لا شيء):
 *  1. التحقق أن اليوم غير مقفل (قيد UNIQUE على daily_closures.close_date).
 *  2. جمع المبيعات النقدية/المحافظ/الآجلة، المشتريات، المصاريف، القات المتبقي.
 *  3. حساب COGS والربح والاحتياط والتوزيع عبر ProfitCalculator (دالة نقية مختبرة).
 *  4. قيد نصيب كل شريك في دفتر حقوق الملكية (PROFIT_SHARE أو LOSS_SHARE).
 *  5. تحديث رصيد الاحتياط.
 *  6. كتابة لقطة الإقفال + سجل التدقيق.
 *
 * ملاحظة مهمة (قرار A4): الأرباح تُقيَّد يومياً عند الإقفال، لكن «الاستحقاق للسحب»
 * يتبع الفترة المختارة — انظر Domain/canWithdraw في VestingRules.
 */
class CloseDayUseCase(
    private val db: QatDatabase,
    private val settings: SettingsRepository,
    private val audit: AuditRepository
) {

    data class Preview(
        val date: Long,
        val salesTotal: Long,
        val cashSales: Long,
        val walletSales: Long,
        val creditSales: Long,
        val purchasesTotal: Long,
        val qalagiPurchased: Int,
        val expensesTotal: Long,
        val remainingQalagi: Int,
        val unitCost: Long,
        val remainingValue: Long,
        val disposition: StockDisposition,
        val carriedFromPrevious: Long,
        val result: ProfitCalculator.DayResult,
        val alreadyClosed: Boolean,
        val marketId: Long? = null,
        val marketName: String? = null
    ) {
        val partnerCount: Int get() = result.partnerCount
        val shares: List<Long> get() = result.shares()
    }

    /** معاينة بلا أي كتابة — تُعرض في شاشة اليومية قبل الإقفال */
    suspend fun preview(
        date: Long = DateUtils.today(),
        remainingQalagi: Int = 0,
        disposition: StockDisposition = StockDisposition.LOSS,
        marketId: Long? = null
    ): Preview {
        val market = marketId?.let { id -> db.marketDao().allOnce().firstOrNull { it.id == id } }
        val s = currentSettings()
        val purchases = db.purchaseDao().observeByDate(date).firstValue()
        val sales = db.saleDao().observeByDate(date).firstValue()
        val methods = db.paymentDao().observeMethods().firstValue()
        val kindById = methods.associate { it.id to it.kind }
        val expenses = db.expenseDao().observeByDate(date).firstValue()

        val cashSales = sales.filter { kindById[it.paymentMethodId] == PaymentKind.CASH && !it.isCredit }.sumOf { it.amount }
        val creditSales = sales.filter { it.isCredit }.sumOf { it.amount }
        val walletSales = sales.filter { kindById[it.paymentMethodId] != PaymentKind.CASH && !it.isCredit }.sumOf { it.amount }
        val salesTotal = cashSales + walletSales + creditSales

        val purchasesTotal = purchases.sumOf { it.totalAmount }
        val qalagiPurchased = purchases.sumOf { it.qalagiTotal }
        val unitCost = if (qalagiPurchased > 0) purchasesTotal / qalagiPurchased else 0
        val remainingValue = remainingQalagi.toLong() * unitCost
        val expensesTotal = expenses.filter { !it.paidFromReserve }.sumOf { it.amount }

        // هل يوجد ترحيل مسجَّل من الأمس؟
        val carried = db.stockDao().carriedFrom(date - 1)?.remainingValue ?: 0L

        val reserveTarget = ProfitCalculator.reserveTargetFor(
            mode = s.reserveMode,
            fixedTarget = s.reserveTarget,
            last7DayProfits = recentProfits(date),
            variablePercent = s.reservePercent
        )

        val result = ProfitCalculator.computeDay(
            ProfitCalculator.DayInput(
                salesTotal = salesTotal,
                purchasesTotal = purchasesTotal,
                remainingQatValue = remainingValue,
                disposition = disposition,
                expensesTotal = expensesTotal,
                reserveBalance = s.reserveBalance,
                reserveTarget = reserveTarget,
                partnerCount = db.partnerDao().getPartners().count().coerceAtLeast(1)
            ),
            carriedFromPrevious = carried
        )

        return Preview(
            date = date, salesTotal = salesTotal, cashSales = cashSales, walletSales = walletSales,
            creditSales = creditSales, purchasesTotal = purchasesTotal, qalagiPurchased = qalagiPurchased,
            expensesTotal = expensesTotal, remainingQalagi = remainingQalagi, unitCost = unitCost,
            remainingValue = remainingValue, disposition = disposition, carriedFromPrevious = carried,
            result = result, alreadyClosed = db.closureDao().getByDate(date) != null,
            marketId = market?.id, marketName = market?.name
        )
    }

    /** تنفيذ الإقفال. يعيد معرّف اللقطة، أو null إن كان اليوم مقفلاً مسبقاً. */
    suspend fun close(preview: Preview): Long? = db.withTransaction {
        val date = preview.date
        if (db.closureDao().getByDate(date) != null) return@withTransaction null

        val now = System.currentTimeMillis()
        val s = currentSettings()
        val partners = db.partnerDao().getPartners()

        // 1) لقطة القات المتبقي
        if (preview.remainingQalagi > 0 || db.stockDao().getByDate(date) != null) {
            db.stockDao().insert(
                StockCountEntity(
                    countDate = date,
                    remainingQalagi = preview.remainingQalagi,
                    unitCost = preview.unitCost,
                    remainingValue = preview.remainingValue,
                    disposition = preview.disposition,
                    carriedFromDate = if (preview.disposition == StockDisposition.CARRY) date else null,
                    createdAt = now
                )
            )
        }

        // 2) لقطة التوزيع
        val distributionId = db.distributionDao().insert(
            ProfitDistributionEntity(
                periodType = ProfitPeriod.DAILY,
                periodStart = date, periodEnd = date,
                grossSales = preview.salesTotal,
                cogs = preview.result.cogs,
                expensesTotal = preview.expensesTotal,
                reserveTopup = preview.result.reserveTopup,
                netProfit = preview.result.netProfit,
                distributable = preview.result.netProfit,
                perPartnerShare = preview.result.perPartnerShare,
                remainder = preview.result.remainder,
                partnerCount = preview.result.partnerCount,
                closedAt = now
            )
        )

        // 3) قيد نصيب كل شريك
        val shares = preview.result.shares()
        partners.forEachIndexed { index, partner ->
            val share = shares.getOrNull(index) ?: return@forEachIndexed
            if (share == 0L) return@forEachIndexed
            db.equityDao().insert(
                EquityEntryEntity(
                    partnerId = partner.id,
                    entryType = if (share > 0) EquityEntryType.PROFIT_SHARE else EquityEntryType.LOSS_SHARE,
                    amountSigned = share,
                    refType = "distribution", refId = distributionId,
                    entryDate = date,
                    note = "توزيع ${DateUtils.full(date)}" + if (share > 0) "" else " (خسارة)",
                    createdAt = now
                )
            )
        }

        // 4) تحديث الاحتياط
        val reserveAfter = s.reserveBalance + preview.result.reserveTopup
        db.settingsDao().upsert(
            SettingsEntity(key = SettingsKeys.RESERVE_BALANCE, value = reserveAfter.toString(), updatedAt = now)
        )

        // 5) لقطة الإقفال
        val snapshot = buildSnapshot(preview, reserveAfter, shares, partners)
        val closureId = db.closureDao().insert(
            DailyClosureEntity(
                closeDate = date,
                openingCash = 0,
                cashSalesTotal = preview.cashSales,
                walletSalesTotal = preview.walletSales,
                creditSalesTotal = preview.creditSales,
                purchasesTotal = preview.purchasesTotal,
                expensesTotal = preview.expensesTotal,
                remainingQatValue = preview.remainingValue,
                remainingQatDisposition = preview.disposition,
                cogs = preview.result.cogs,
                reserveBefore = s.reserveBalance,
                reserveTopup = preview.result.reserveTopup,
                reserveAfter = reserveAfter,
                grossProfit = preview.result.operatingProfit,
                netProfit = preview.result.netProfit,
                distributionId = distributionId,
                perPartnerShare = preview.result.perPartnerShare,
                remainder = preview.result.remainder,
                reportSnapshot = snapshot,
                closedAt = now,
                marketId = preview.marketId,
                marketName = preview.marketName
            )
        )

        audit.log(
            entity = "daily_closure", entityId = closureId, action = AuditAction.CLOSE_DAY,
            after = "إقفال ${DateUtils.full(date)} · صافي ${preview.result.netProfit} ر.ي · احتياط +${preview.result.reserveTopup}"
        )
        closureId
    }

    /** تقرير اليوم النصي — يُخزَّن مع اللقطة ويُشارك بضغطة */
    fun buildSnapshot(preview: Preview, reserveAfter: Long, shares: List<Long>, partners: List<PartnerEntity>): String {
        val r = preview.result
        val sb = StringBuilder()
        sb.appendLine("📒 تقرير إقفال ${DateUtils.arabicFull(preview.date)}")
        preview.marketName?.let { sb.appendLine("🏬 السوق: $it") }
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        sb.appendLine("المبيعات: ${Money.format(preview.salesTotal)} ر.ي")
        sb.appendLine("  نقد: ${Money.format(preview.cashSales)} · محافظ: ${Money.format(preview.walletSales)} · آجل: ${Money.format(preview.creditSales)}")
        sb.appendLine("مشتريات القات: ${Money.format(preview.purchasesTotal)} ر.ي (${preview.qalagiPurchased} علاقي)")
        sb.appendLine("تكلفة البضاعة المباعة: ${Money.format(r.cogs)} ر.ي")
        if (preview.carriedFromPrevious > 0) sb.appendLine("مخزون مُرحَّل من الأمس: ${Money.format(preview.carriedFromPrevious)} ر.ي")
        sb.appendLine("القات المتبقي: ${preview.remainingQalagi} علاقي = ${Money.format(preview.remainingValue)} ر.ي")
        sb.appendLine("  → ${if (preview.disposition == StockDisposition.LOSS) "خسارة فورية (افتراضي)" else "مُرحَّل لليوم التالي"}")
        sb.appendLine("المصاريف التشغيلية: ${Money.format(preview.expensesTotal)} ر.ي")
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        sb.appendLine("الربح التشغيلي: ${Money.format(r.operatingProfit)} ر.ي")
        sb.appendLine("احتياط اليوم: ${Money.format(r.reserveTopup)} ر.ي (الرصيد ${Money.format(reserveAfter)})")
        sb.appendLine("الصافي الموزَّع: ${Money.format(r.netProfit)} ر.ي")
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        partners.forEachIndexed { i, p ->
            val v = shares.getOrNull(i) ?: 0
            sb.appendLine("${p.shortName}: ${Money.format(v)} ر.ي")
        }
        if (r.remainder != 0L) sb.appendLine("(باقي القسمة ${Money.format(r.remainder)} ر.ي أُضيف للأول)")
        return sb.toString()
    }

    private suspend fun recentProfits(date: Long): List<Long> =
        db.closureDao().observeRange(date - 7, date - 1).firstValue().map { it.netProfit }

    private suspend fun currentSettings() = settings.current()
}

/** قراءة أول قيمة من تدفق مرة واحدة (داخل المعاملات) */
private suspend fun <T> Flow<T>.firstValue(): T = first()
