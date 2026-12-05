package ye.qatledger.domain.calc

/**
 * بند الانسحاب — حاسبة تسوية (دالة نقية):
 *  • استحقاق الانسحاب = 50% من رأس مال الشريك.
 *  • لا يُدفع إن كان المشروع في وضع أزمة (يقرره المحاسب وحده).
 *  • ولا يُدفع إن كان الدفع سيضر بالسيولة (كاش + محافظ) مقارنة بالالتزامات.
 *  • المطالبة وقت الانهيار تُعتبر إخلالاً بالأمانة (بند العقد) — تُعرض كتحذير.
 */
object ExitSettlement {

    data class Input(
        val partnerCapital: Long,
        val partnerProfit: Long,
        val crisisMode: Boolean,
        val liquidity: Long,
        val liabilities: Long
    )

    data class Result(
        val entitlement: Long,
        val canPay: Boolean,
        val reason: String,
        val remainingAfterPay: Long
    )

    fun evaluate(input: Input): Result {
        val entitlement = (input.partnerCapital * 50) / 100
        val safetyBuffer = input.liabilities
        val remainingAfter = input.liquidity - entitlement

        return when {
            entitlement <= 0 -> Result(0, false, "لا يوجد رأس مال مسجَّل لهذا الشريك", input.liquidity)
            input.crisisMode -> Result(
                entitlement, false,
                "المشروع في وضع أزمة مالية (بقرار المحاسب) — لا إلزام بالدفع حتى يتعافى",
                input.liquidity
            )
            remainingAfter < safetyBuffer -> Result(
                entitlement, false,
                "الدفع سيضر بالسيولة: يتبقى ${remainingAfter} ر.ي مقابل التزامات ${safetyBuffer} ر.ي",
                remainingAfter
            )
            else -> Result(
                entitlement, true,
                "يمكن صرف 50% من رأس المال مع بقاء هامش أمان للالتزامات",
                remainingAfter
            )
        }
    }
}
