package ye.qatledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ye.qatledger.domain.calc.ProfitCalculator
import ye.qatledger.domain.calc.ProfitCalculator.DayInput
import ye.qatledger.domain.model.StockDisposition

/**
 * اختبارات الحساب الأساسية — نفس الأمثلة المكتوبة في docs/plan/BUILD-PLAN.md (بند 6.1).
 * تُشغَّل بـ ./gradlew testDebugUnitTest (وفي CI على كل push).
 */
class ProfitCalculatorTest {

    private fun input(
        sales: Long = 96_000,
        purchases: Long = 48_000,
        remaining: Long = 3_600,
        disposition: StockDisposition = StockDisposition.LOSS,
        expenses: Long = 4_200,
        reserveBalance: Long = 15_000,
        reserveTarget: Long = 20_000
    ) = DayInput(sales, purchases, remaining, disposition, expenses, reserveBalance, reserveTarget)

    @Test
    fun `loss disposition matches the documented example`() {
        val r = ProfitCalculator.computeDay(input())
        assertEquals(48_000L, r.cogs)
        assertEquals(3_600L, r.lostStockValue)
        assertEquals(0L, r.carriedStockValue)
        assertEquals(43_800L, r.operatingProfit)
        assertEquals(5_000L, r.reserveTopup)
        assertEquals(38_800L, r.netProfit)
        assertEquals(12_933L, r.perPartnerShare)
        assertEquals(1L, r.remainder)
        assertEquals(listOf(12_934L, 12_933L, 12_933L), r.shares())
        assertEquals(38_800L, r.shares().sum())
    }

    @Test
    fun `carry disposition keeps stock as an asset`() {
        val r = ProfitCalculator.computeDay(input(disposition = StockDisposition.CARRY))
        assertEquals(44_400L, r.cogs)
        assertEquals(3_600L, r.carriedStockValue)
        assertEquals(0L, r.lostStockValue)
        assertEquals(47_400L, r.operatingProfit)
        assertEquals(42_400L, r.netProfit)
        assertEquals(14_133L, r.perPartnerShare)
        assertEquals(1L, r.remainder)
        assertEquals(42_400L, r.shares().sum())
    }

    @Test
    fun `carried stock from previous day increases cost of goods`() {
        val r = ProfitCalculator.computeDay(input(disposition = StockDisposition.CARRY), carriedFromPrevious = 3_600)
        assertEquals(48_000L, r.cogs)
        assertEquals(43_800L, r.operatingProfit)
    }

    @Test
    fun `loss day never tops up the reserve`() {
        val r = ProfitCalculator.computeDay(input(sales = 20_000))
        assertTrue(r.operatingProfit < 0)
        assertEquals(0L, r.reserveTopup)
        assertEquals(r.operatingProfit, r.netProfit)
        assertEquals(r.netProfit, r.shares().sum())
    }

    @Test
    fun `reserve top-up never exceeds the daily profit`() {
        val r = ProfitCalculator.computeDay(input(sales = 30_000, purchases = 10_000, expenses = 0, reserveBalance = 0, reserveTarget = 50_000))
        assertEquals(20_000L, r.operatingProfit)
        assertEquals(20_000L, r.reserveTopup)
        assertEquals(0L, r.netProfit)
    }

    @Test
    fun `remainder goes only to the first partner and never vanishes`() {
        // 96,001 → صافي 38,801 → 38,801 ÷ 3 = 12,933 والباقي 2 ريال للأول
        val r = ProfitCalculator.computeDay(input(sales = 96_001))
        assertEquals(38_801L, r.netProfit)
        assertEquals(2L, r.remainder)
        assertEquals(listOf(12_935L, 12_933L, 12_933L), r.shares())
        assertEquals(r.netProfit, r.shares().sum())
    }

    @Test
    fun `loss shares are split equally and always sum to the net result`() {
        val r = ProfitCalculator.computeDay(input(sales = 20_000))
        assertEquals(-32_200L, r.netProfit)
        assertEquals(r.netProfit, r.shares().sum())
        assertEquals(-10_733L, r.perPartnerShare)
    }

    @Test
    fun `variable reserve target is a share of the 7-day average`() {
        val target = ProfitCalculator.variableReserveTarget(listOf(10_000, 20_000, 30_000), 10)
        assertEquals(2_000L, target)
    }
}
