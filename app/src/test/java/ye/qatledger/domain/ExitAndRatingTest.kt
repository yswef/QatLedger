package ye.qatledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ye.qatledger.domain.calc.CrisisEvaluator
import ye.qatledger.domain.calc.ExitSettlement
import ye.qatledger.domain.calc.SupplierRating

class ExitAndRatingTest {

    private fun exit(capital: Long = 100_000, crisis: Boolean = false, liquidity: Long = 200_000, liabilities: Long = 50_000) =
        ExitSettlement.evaluate(ExitSettlement.Input(capital, 30_000, crisis, liquidity, liabilities))

    @Test
    fun `half of the capital is the entitlement`() {
        assertEquals(50_000L, exit().entitlement)
    }

    @Test
    fun `payout is blocked during a crisis`() {
        val r = exit(crisis = true)
        assertFalse(r.canPay)
        assertTrue(r.reason.contains("أزمة"))
    }

    @Test
    fun `payout is blocked when it would break liquidity`() {
        val r = exit(liquidity = 70_000, liabilities = 50_000)
        assertFalse(r.canPay)
        assertEquals(20_000L, r.remainingAfterPay)
    }

    @Test
    fun `payout is allowed with a healthy buffer`() {
        assertTrue(exit().canPay)
    }

    @Test
    fun `supplier rating rewards sell-through and regularity`() {
        val good = SupplierRating.stars(purchasedQalagi = 60, soldQalagi = 60, remainingAsLoss = 0, activeDays = 6, manual = 5)
        val weak = SupplierRating.stars(purchasedQalagi = 60, soldQalagi = 20, remainingAsLoss = 20, activeDays = 1, manual = 2)
        // مثال محسوب: (60 تصريف كامل، انتظام 6 أيام، تقييم 5) → 5 نجوم
        assertEquals(5, good)
        // وأداء ضعيف (تصريف 33%، يوم واحد، تقييم 2) → 3 نجوم كحد أعلى
        assertTrue("تقييم $weak يجب أن يكون أقل من الممتاز", weak < good)
        assertTrue(weak in 1..3)
        assertEquals(5, SupplierRating.stars(100, 100, 0, 10, 5))
    }

    @Test
    fun `crisis streak counts consecutive loss days`() {
        assertEquals(3, CrisisEvaluator.consecutiveLossDays(listOf(-100, -50, -10, 200, -5)))
        assertEquals(0, CrisisEvaluator.consecutiveLossDays(listOf(10, -5)))
    }
}

class ReportBuildersTest {
    @org.junit.Test
    fun `period report contains all key numbers`() {
        val text = ye.qatledger.domain.report.ReportBuilders.periodReport(
            summary = ye.qatledger.domain.report.PeriodSummary(
                from = 0, to = 0, salesTotal = 96_000, purchasesTotal = 48_000,
                expensesTotal = 4_200, reserveTotal = 5_000, netProfit = 38_800,
                daysClosed = 1, avgDailyProfit = 38_800
            ),
            partners = listOf(ye.qatledger.domain.report.PartnerLine("يوسف", 100_000, 12_934, 5_000, 107_934)),
            sarRate = 140, usdRate = 530, periodLabel = "اختبار"
        )
        org.junit.Assert.assertTrue(text.contains("38,800"))
        org.junit.Assert.assertTrue(text.contains("يوسف"))
        org.junit.Assert.assertTrue(text.contains("277")) // 38,800 ÷ 140
    }

    @org.junit.Test
    fun `purchases report groups by supplier`() {
        val text = ye.qatledger.domain.report.ReportBuilders.purchasesReport(
            0, 0,
            listOf(
                ye.qatledger.domain.report.PurchaseLine("أبو علي", 40, 48_000),
                ye.qatledger.domain.report.PurchaseLine("أبو علي", 10, 12_000),
                ye.qatledger.domain.report.PurchaseLine("الحيمي", 20, 25_000)
            )
        )
        org.junit.Assert.assertTrue(text.contains("أبو علي: 50 علاقي"))
        org.junit.Assert.assertTrue(text.contains("الحيمي: 20 علاقي"))
    }
}
