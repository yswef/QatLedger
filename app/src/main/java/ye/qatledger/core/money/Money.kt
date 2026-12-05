package ye.qatledger.core.money

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * كل المبالغ في التطبيق تُخزَّن كأعداد صحيحة من الريال اليمني (Long).
 * لا كسور، لا أرقام عشرية عائمة → لا أخطاء تقريب متراكمة.
 */
object Money {

    private val intFormat = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    private val oneDecimal = DecimalFormat("#,##0.#", DecimalFormatSymbols(Locale.US))

    /** 12345 → "12,345" */
    fun format(amount: Long): String = intFormat.format(amount)

    /** 12345 → "12,345 ر.ي" */
    fun yer(amount: Long): String = "${format(amount)} ر.ي"

    /** مبلغ مختصر للبطاقات الصغيرة: 1.2 مليون / 12.3 ألف */
    fun compact(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000 -> sign + oneDecimal.format(abs / 1_000_000.0) + "م"
            abs >= 10_000 -> sign + oneDecimal.format(abs / 1_000.0) + "ألف"
            else -> format(amount)
        }
    }

    /** تحويل إلى ريال سعودي بمنزلتين تبريزيتين للعرض */
    fun toSar(amountYer: Long, sarRate: Long): Double =
        if (sarRate <= 0) 0.0 else amountYer.toDouble() / sarRate

    fun toUsd(amountYer: Long, usdRate: Long): Double =
        if (usdRate <= 0) 0.0 else amountYer.toDouble() / usdRate

    /** سطر مزدوج العملة: "12,345 ر.ي · 88 ر.س · 23 $" */
    fun dual(amountYer: Long, sarRate: Long, usdRate: Long): String {
        val sar = toSar(amountYer, sarRate).roundToLong()
        val usd = toUsd(amountYer, usdRate)
        val usdText = oneDecimal.format(usd)
        return "${format(amountYer)} ر.ي · ${format(sar)} ر.س · ${usdText} $"
    }

    /** إدخال المستخدم: يقبل "١٢٣٤" العربية والفواصل والأرقام اللاتينية */
    fun parseInput(text: String): Long? {
        val normalized = text
            .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3')
            .replace('٤', '4').replace('٥', '5').replace('٦', '6').replace('٧', '7')
            .replace('٨', '8').replace('٩', '9')
            .filter { it.isDigit() || it == '-' }
        if (normalized.isEmpty() || normalized == "-") return null
        return normalized.toLongOrNull()
    }

    fun sarToYer(sar: Double, sarRate: Long): Long = (sar * sarRate).roundToLong()
    fun usdToYer(usd: Double, usdRate: Long): Long = (usd * usdRate).roundToLong()
}
