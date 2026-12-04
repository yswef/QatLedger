package ye.qatledger.domain.calc

import ye.qatledger.domain.model.ReserveMode
import ye.qatledger.domain.model.StockDisposition

/**
 * حسابات اليوم — دوال نقية (Pure) بلا اعتماد على Room أو Android.
 * أساس الربح: تكلفة البضاعة المباعة (COGS) كما اخترت في القرار A1.
 *
 *   COGS = مشتريات اليوم − قيمة المتبقي المرحَّل
 *   ربح تشغيلي = المبيعات − COGS − المصاريف التشغيلية
 *   احتياط = min(target − balance, max(ربح تشغيلي, 0))
 *   صافي = ربح تشغيلي − احتياط
 */
object ProfitCalculator {

    data class DayInput(
        val salesTotal: Long,
        val purchasesTotal: Long,
        val remainingQatValue: Long,
        val disposition: StockDisposition,
        val expensesTotal: Long,
        val reserveBalance: Long,
        val reserveTarget: Long,
        val partnerCount: Int = 3
    )

    data class DayResult(
        /** قيمة المتبقي التي تُطرح من المشتريات (صفر في حالة الخسارة الفورية) */
        val carriedStockValue: Long,
        val lostStockValue: Long,
        val cogs: Long,
        val expenses: Long,
        val operatingProfit: Long,
        val reserveTopup: Long,
        val netProfit: Long,
        val perPartnerShare: Long,
        val remainder: Long,
        val partnerCount: Int
    ) {
        /** نصيب كل شريك بالترتيب: الأول يأخذ الباقي (0..2 ريال) */
        fun shares(): List<Long> = when {
            partnerCount <= 0 -> emptyList()
            remainder == 0L -> List(partnerCount) { perPartnerShare }
            else -> List(partnerCount) { i -> if (i == 0) perPartnerShare + remainder else perPartnerShare }
        }
    }

    /**
     * @param carriedFromPrevious قيمة مخزون مُرحَّل من اليوم السابق (يُضاف إلى COGS لأنه استُهلك اليوم)
     */
    fun computeDay(input: DayInput, carriedFromPrevious: Long = 0): DayResult {
        val effectivePurchases = input.purchasesTotal + carriedFromPrevious
        val carried = if (input.disposition == StockDisposition.CARRY) input.remainingQatValue else 0L
        val lost = if (input.disposition == StockDisposition.LOSS) input.remainingQatValue else 0L

        val cogs = (effectivePurchases - carried).coerceAtLeast(0)
        val operating = input.salesTotal - cogs - input.expensesTotal

        val topup = when {
            input.reserveTarget <= 0 -> 0L
            operating <= 0 -> 0L
            else -> (input.reserveTarget - input.reserveBalance).coerceIn(0, operating)
        }
        val net = operating - topup
        val count = input.partnerCount.coerceAtLeast(1)
        // الخسارة تُقسم أيضاً بالتساوي (المبلغ سالب، والقسمة الصحيحة تُقرّب نحو الصفر)
        val per = net / count
        val remainder = net - per * count

        return DayResult(
            carriedStockValue = carried,
            lostStockValue = lost,
            cogs = cogs,
            expenses = input.expensesTotal,
            operatingProfit = operating,
            reserveTopup = topup,
            netProfit = net,
            perPartnerShare = per,
            remainder = remainder,
            partnerCount = count
        )
    }

    /** النمط المتغيّر للاحتياط: نسبة من متوسط ربح آخر 7 أيام (بحد أدنى صفر) */
    fun variableReserveTarget(last7DayProfits: List<Long>, percent: Int): Long {
        if (last7DayProfits.isEmpty()) return 0
        val avg = last7DayProfits.sum() / last7DayProfits.size
        return ((avg * percent).toDouble() / 100.0).toLong().coerceAtLeast(0)
    }

    fun reserveTargetFor(
        mode: ReserveMode,
        fixedTarget: Long,
        last7DayProfits: List<Long>,
        variablePercent: Int
    ): Long = when (mode) {
        ReserveMode.FIXED -> fixedTarget
        ReserveMode.VARIABLE -> variableReserveTarget(last7DayProfits, variablePercent)
    }
}
