package ye.qatledger.domain.calc

/**
 * مؤشرات الأزمة المالية — تُعرض للمحاسب ليقرر (القرار النهائي له وحده).
 * لا تُفعَّل تلقائياً: التطبيق يقترح، والمحاسب يعتمد.
 */
object CrisisEvaluator {

    data class Indicators(
        val liquidity: Long,
        val liabilities: Long,
        val consecutiveLossDays: Int,
        val reserveBalance: Long,
        val reserveTarget: Long
    ) {
        val liquidityBelowLiabilities: Boolean get() = liquidity < liabilities
        val longLossStreak: Boolean get() = consecutiveLossDays >= 7
        val reserveEmpty: Boolean get() = reserveTarget > 0 && reserveBalance <= 0

        /** اقتراح للمحاسب مع الأسباب */
        val suggestedCrisis: Boolean get() = liquidityBelowLiabilities || longLossStreak

        val reasons: List<String>
            get() = buildList {
                if (liquidityBelowLiabilities) add("السيولة أقل من الالتزامات")
                if (longLossStreak) add("خسائر متتالية $consecutiveLossDays يوماً")
                if (reserveEmpty) add("الاحتياطي فارغ")
            }
    }

    fun evaluate(input: Indicators): Outcome = Outcome(input)

    /** نتيجة مختصرة للعرض: الاقتراح + الأسباب (كما هي) */
    data class Outcome(private val i: Indicators) {
        val suggestedCrisis: Boolean get() = i.suggestedCrisis
        val reasons: List<String> get() = i.reasons
        val consecutiveLossDays: Int get() = i.consecutiveLossDays
    }

    /**
     * عدد الأيام الخاسرة المتتالية.
     * تُمرَّر الأرباح من الأحدث إلى الأقدم (ترتيب observeRecent الافتراضي).
     */
    fun consecutiveLossDays(netProfitsNewestFirst: List<Long>): Int =
        netProfitsNewestFirst.takeWhile { it < 0 }.size
}
