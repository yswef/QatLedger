package ye.qatledger.domain.calc

import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.EquityEntryType
import ye.qatledger.domain.model.ProfitPeriod

/**
 * استحقاق الأرباح للسحب (قرار A4):
 * الأرباح تُقيَّد يومياً في دفتر الشريك عند الإقفال، لكنها لا تصبح قابلة للسحب
 * إلا عند نهاية فترة التوزيع المختارة (أسبوعي/نصف شهري/شهري).
 * في النمط اليومي كل شيء مُستحق فوراً.
 *
 * دالة نقية — بلا Room — وقابلة للاختبار.
 */
object Vesting {

    data class Entry(val type: EquityEntryType, val amountSigned: Long, val entryDate: Long)

    data class Result(
        val balance: Long,
        val unrealisedProfit: Long,
        val pendingDraws: Long,
        /** المتاح فعلاً للسحب */
        val available: Long
    )

    fun compute(
        entries: List<Entry>,
        pendingDraws: Long,
        today: Long,
        period: ProfitPeriod
    ): Result {
        val balance = entries.sumOf { it.amountSigned }
        val unrealised = if (period == ProfitPeriod.DAILY) {
            0L
        } else {
            val start = DateUtils.periodStart(today, period)
            entries.filter {
                it.type == EquityEntryType.PROFIT_SHARE || it.type == EquityEntryType.LOSS_SHARE
            }.filter { it.entryDate in start..today }
                .sumOf { it.amountSigned }
        }
        val available = (balance - unrealised - pendingDraws)
        return Result(
            balance = balance,
            unrealisedProfit = unrealised,
            pendingDraws = pendingDraws,
            available = available
        )
    }

    /** نهاية الفترة الحالية — تُعرض للشريك: «أرباحك تُستحق في …» */
    fun vestingDate(today: Long, period: ProfitPeriod): Long = DateUtils.periodEnd(today, period)
}
