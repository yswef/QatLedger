package ye.qatledger.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.calc.Vesting
import ye.qatledger.domain.model.EquityEntryType
import ye.qatledger.domain.model.ProfitPeriod

class VestingTest {

    @Test
    fun `daily period makes every entry available immediately`() {
        val today = DateUtils.today()
        val r = Vesting.compute(
            entries = listOf(
                Vesting.Entry(EquityEntryType.CAPITAL_IN, 100_000, today),
                Vesting.Entry(EquityEntryType.PROFIT_SHARE, 12_000, today)
            ),
            pendingDraws = 3_000, today = today, period = ProfitPeriod.DAILY
        )
        assertEquals(112_000L, r.balance)
        assertEquals(0, r.unrealisedProfit)
        assertEquals(109_000L, r.available)
    }

    @Test
    fun `monthly period holds this months profit until the period ends`() {
        val today = DateUtils.today()
        val start = DateUtils.startOfMonth(today)
        val previousMonthDay = start - 5
        val r = Vesting.compute(
            entries = listOf(
                Vesting.Entry(EquityEntryType.CAPITAL_IN, 50_000, previousMonthDay),
                Vesting.Entry(EquityEntryType.PROFIT_SHARE, 6_000, previousMonthDay),
                Vesting.Entry(EquityEntryType.PROFIT_SHARE, 4_000, today)
            ),
            pendingDraws = 0, today = today, period = ProfitPeriod.MONTHLY
        )
        assertEquals(60_000L, r.balance)
        assertEquals(4_000, r.unrealisedProfit)
        assertEquals(56_000L, r.isAvailable())
    }

    private fun Vesting.Result.isAvailable(): Long = available

    @Test
    fun `pending draws reduce the available amount`() {
        val today = DateUtils.today()
        val r = Vesting.compute(
            entries = listOf(Vesting.Entry(EquityEntryType.CAPITAL_IN, 10_000, today)),
            pendingDraws = 2_500, today = today, period = ProfitPeriod.DAILY
        )
        assertEquals(7_500, r.available)
    }
}

class CrisisAndExitTest {
    @org.junit.Test
    fun `crisis suggested when liquidity below liabilities`() {
        val outcome = ye.qatledger.domain.calc.CrisisEvaluator.evaluate(
            ye.qatledger.domain.calc.CrisisEvaluator.Indicators(
                liquidity = 40_000, liabilities = 60_000,
                consecutiveLossDays = 0, reserveBalance = 10_000, reserveTarget = 20_000
            )
        )
        org.junit.Assert.assertTrue(outcome.suggestedCrisis)
        org.junit.Assert.assertTrue(outcome.reasons.any { it.contains("السيولة") })
    }

    @org.junit.Test
    fun `exit blocked in crisis even with liquidity`() {
        val r = ye.qatledger.domain.calc.ExitSettlement.evaluate(
            ye.qatledger.domain.calc.ExitSettlement.Input(
                partnerCapital = 100_000, partnerProfit = 20_000,
                crisisMode = true, liquidity = 500_000, liabilities = 0
            )
        )
        org.junit.Assert.assertEquals(50_000L, r.entitlement)
        org.junit.Assert.assertFalse(r.canPay)
    }
}
