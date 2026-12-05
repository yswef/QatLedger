package ye.qatledger.domain.calc

/**
 * تقييم الرعوي من أداء المبيعات (1–5 نجوم) — دالة نقية.
 * الأوزان كما في الخطة: التصريف 45% · انتظام التوريد 25% · حجم البضاعة 20% · تقييم المحاسب 10%.
 * التقييم اليدوي لا يُلغي الحساب بل يُدمج معه بوزن صغير.
 */
object SupplierRating {

    fun stars(
        purchasedQalagi: Int,
        soldQalagi: Int,
        remainingAsLoss: Int,
        activeDays: Int,
        manual: Int? = null
    ): Int {
        if (purchasedQalagi <= 0 && activeDays == 0) return manual ?: 3

        // نسبة التصريف (بلا مبيعات مسجّلة نفترض 70% لتجنّب معاقبة بيانات ناقصة)
        val sellThrough = if (purchasedQalagi > 0) {
            (soldQalagi.toDouble() / purchasedQalagi).coerceIn(0.0, 1.0)
        } else 0.7

        val lossRatio = if (purchasedQalagi > 0) {
            (remainingAsLoss.toDouble() / purchasedQalagi).coerceIn(0.0, 1.0)
        } else 0.0

        // انتظام التوريد: 6 أيام نشاط أو أكثر = ممتاز
        val regularity = (activeDays.toDouble() / 6.0).coerceIn(0.0, 1.0)

        // حجم البضاعة: 60 علاقي أو أكثر = ممتاز
        val volume = (purchasedQalagi.toDouble() / 60.0).coerceIn(0.0, 1.0)

        val manualScore = manual?.let { ((it - 1) / 4.0).coerceIn(0.0, 1.0) } ?: 0.6

        val score =
            sellThrough * 0.45 +
                regularity * 0.25 +
                volume * 0.20 +
                manualScore * 0.10 -
                lossRatio * 0.10

        val stars = Math.round(1 + score.coerceIn(0.0, 1.0) * 4).toInt()
        return stars.coerceIn(1, 5)
    }

    fun starString(stars: Int): String = "★".repeat(stars.coerceIn(1, 5)) + "☆".repeat((5 - stars).coerceIn(0, 4))
}
