package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.dao.WalletBalanceRow
import ye.qatledger.data.local.entity.DailyClosureEntity
import ye.qatledger.data.local.entity.DrawEntity
import ye.qatledger.data.local.entity.ExpenseEntity
import ye.qatledger.data.local.entity.PartnerEntity
import ye.qatledger.data.local.entity.PaymentMethodEntity
import ye.qatledger.data.local.entity.PurchaseEntity
import ye.qatledger.data.local.entity.SaleEntity
import ye.qatledger.data.local.entity.WalletEntity
import ye.qatledger.domain.model.DebtDirection
import ye.qatledger.domain.model.DrawStatus
import ye.qatledger.domain.model.PaymentKind

/** كل أرقام الرئيسية في لقطة واحدة، محدَّثة لحظياً من Room */
data class DashboardState(
    val today: Long = DateUtils.today(),
    val salesTotal: Long = 0,
    val purchasesTotal: Long = 0,
    val qalagiQty: Int = 0,
    val expensesTotal: Long = 0,
    val cashBalance: Long = 0,
    val walletsTotal: Long = 0,
    val pendingDrawsCount: Int = 0,
    val pendingDrawsTotal: Long = 0,
    val receivables: Long = 0,
    val payables: Long = 0,
    val reserveBalance: Long = 0,
    val reserveTarget: Long = 0,
    val sarRate: Long = 140,
    val usdRate: Long = 530,
    val isClosed: Boolean = false,
    val closure: DailyClosureEntity? = null,
    val last7Days: List<DayBar> = emptyList(),
    val partnerShares: List<PartnerShare> = emptyList()
) {
    /** صافي تقديري قبل الاحتياط والتوزيع — يُستبدل بالرقم النهائي عند الإقفال */
    val netToday: Long get() = salesTotal - purchasesTotal - expensesTotal
    val liquidity: Long get() = cashBalance + walletsTotal
    val reserveGap: Long get() = (reserveTarget - reserveBalance).coerceAtLeast(0)
}

data class DayBar(val day: Long, val label: String, val sales: Long, val profit: Long)

data class PartnerShare(val name: String, val amount: Long, val color: String?)

/**
 * مستودع الرئيسية: يجمع المبيعات/المشتريات/المصاريف/المحافظ/السحوبات/الديون/الاحتياط
 * في تدفق واحد. لا يوجد أي حساب مالي معقّد هنا — التوزيع الدقيق في domain/calc عند الإقفال.
 */
class DashboardRepository(
    private val db: QatDatabase,
    private val settingsRepo: SettingsRepository
) {

    /** تدفق واحد يجمع كل الجداول المطلوبة؛ الأنواع مختلفة لذا Flow<Any?> */
    private fun observeRaw(today: Long): Flow<List<Any?>> {
        val flows: List<Flow<Any?>> = listOf(
            db.saleDao().observeByDate(today),
            db.purchaseDao().observeByDate(today),
            db.expenseDao().observeByDate(today),
            db.paymentDao().observeWallets(),
            db.paymentDao().observeAllBalances(),
            db.paymentDao().observeMethods(),
            db.drawDao().observePending(),
            db.debtDao().observeOutstanding(DebtDirection.RECEIVABLE),
            db.debtDao().observeOutstanding(DebtDirection.PAYABLE),
            db.closureDao().observeByDate(today),
            db.closureDao().observeRange(today - 6, today),
            settingsRepo.settings,
            db.partnerDao().observePartners()
        )
        return combine(flows) { values -> values.toList() }
    }

    fun observe(today: Long = DateUtils.today()): Flow<DashboardState> =
        observeRaw(today).map { values -> build(values, today) }

    @Suppress("UNCHECKED_CAST")
    private fun build(values: List<Any?>, today: Long): DashboardState {
        val sales = values[0] as List<SaleEntity>
        val purchases = values[1] as List<PurchaseEntity>
        val expenses = values[2] as List<ExpenseEntity>
        val walletRows = values[3] as List<WalletEntity>
        val balances = values[4] as List<WalletBalanceRow>
        val methods = values[5] as List<PaymentMethodEntity>
        val pendingDraws = values[6] as List<DrawEntity>
        val receivables = values[7] as Long
        val payables = values[8] as Long
        val closure = values[9] as DailyClosureEntity?
        val weekClosures = values[10] as List<DailyClosureEntity>
        val settings = values[11] as AppSettings
        val partners = values[12] as List<PartnerEntity>

        val kindByMethod = methods.associate { it.id to it.kind }
        val walletById = walletRows.associateBy { it.id }

        // أرصدة المحافظ: حركات الدفتر + الرصيد الافتتاحي لكل محفظة
        var cash = 0L
        var walletSum = 0L
        balances.forEach { row ->
            val wallet = walletById[row.walletId]
            if (wallet != null) {
                val total = row.balance + wallet.openingBalance
                if (kindByMethod[wallet.paymentMethodId] == PaymentKind.CASH) cash += total else walletSum += total
            }
        }

        val salesTotal = sales.sumOf { it.amount }
        val purchasesTotal = purchases.sumOf { it.totalAmount }
        val qalagi = purchases.sumOf { it.qalagiTotal }
        val expensesTotal = expenses.filter { !it.paidFromReserve }.sumOf { it.amount }
        val pendingTotal = pendingDraws.sumOf { it.amount }

        val weekStart = today - 6
        val byDay = (weekStart..today).map { day ->
            val c = weekClosures.firstOrNull { it.closeDate == day }
            DayBar(
                day = day,
                label = DateUtils.weekdayShort(day),
                sales = c?.let { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal }
                    ?: if (day == today) salesTotal else 0L,
                profit = c?.netProfit ?: 0L
            )
        }

        val perPartner = closure?.perPartnerShare ?: 0L
        val shares = partners.map { PartnerShare(it.shortName, perPartner, it.avatarColor) }

        return DashboardState(
            today = today,
            salesTotal = salesTotal,
            purchasesTotal = purchasesTotal,
            qalagiQty = qalagi,
            expensesTotal = expensesTotal,
            cashBalance = cash,
            walletsTotal = walletSum,
            pendingDrawsCount = pendingDraws.count { it.status == DrawStatus.PENDING_SIGNATURE },
            pendingDrawsTotal = pendingTotal,
            receivables = receivables,
            payables = payables,
            reserveBalance = settings.reserveBalance,
            reserveTarget = settings.reserveTarget,
            sarRate = settings.sarRate,
            usdRate = settings.usdRate,
            isClosed = closure != null,
            closure = closure,
            last7Days = byDay,
            partnerShares = shares
        )
    }
}
