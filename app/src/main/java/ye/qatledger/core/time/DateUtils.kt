package ye.qatledger.core.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * كل التواريخ اليومية تُخزَّن كـ epochDay (عدد الأيام من 1970-01-01 بتوقيت UTC)،
 * وكل اللحظات كـ epoch millis. هذا يحفظ الترتيب والمقارنة بدون أي غموض مناطق زمنية.
 */
object DateUtils {

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun today(): Long = LocalDate.now(zone).toEpochDay()

    fun toDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun nowMillis(): Long = System.currentTimeMillis()

    /** 04/12 */
    fun short(epochDay: Long): String {
        val d = toDate(epochDay)
        return "%02d/%02d".format(d.dayOfMonth, d.monthValue)
    }

    /** 04/12/2026 */
    fun full(epochDay: Long): String {
        val d = toDate(epochDay)
        return "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
    }

    /** الأحد، 04 ديسمبر 2026 */
    fun arabicFull(epochDay: Long): String {
        val d = toDate(epochDay)
        return "${weekdayAr(d)}، ${"%02d".format(d.dayOfMonth)} ${monthAr(d)} ${d.year}"
    }

    fun weekdayAr(epochDay: Long): String = weekdayAr(toDate(epochDay))

    fun weekdayAr(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> "السبت"
        DayOfWeek.SUNDAY -> "الأحد"
        DayOfWeek.MONDAY -> "الاثنين"
        DayOfWeek.TUESDAY -> "الثلاثاء"
        DayOfWeek.WEDNESDAY -> "الأربعاء"
        DayOfWeek.THURSDAY -> "الخميس"
        DayOfWeek.FRIDAY -> "الجمعة"
    }

    fun weekdayShort(epochDay: Long): String = weekdayAr(epochDay).removePrefix("ال").take(1)

    fun monthAr(date: LocalDate): String = when (date.monthValue) {
        1 -> "يناير"; 2 -> "فبراير"; 3 -> "مارس"; 4 -> "أبريل"; 5 -> "مايو"; 6 -> "يونيو"
        7 -> "يوليو"; 8 -> "أغسطس"; 9 -> "سبتمبر"; 10 -> "أكتوبر"; 11 -> "نوفمبر"
        else -> "ديسمبر"
    }

    /** بداية الأسبوع (السبت) — العرف في اليمن */
    fun startOfWeek(epochDay: Long): Long {
        val date = toDate(epochDay)
        // «الأسبوع» يبدأ السبت في العرف اليمني: نعود للسبت السابق أو نفسه
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)).toEpochDay()
    }

    fun startOfMonth(epochDay: Long): Long =
        toDate(epochDay).withDayOfMonth(1).toEpochDay()

    fun endOfMonth(epochDay: Long): Long {
        val date = toDate(epochDay)
        return date.withDayOfMonth(date.lengthOfMonth()).toEpochDay()
    }

    /** نصف الشهر: 1–15 و 16–نهاية الشهر */
    fun startOfSemiMonth(epochDay: Long): Long {
        val date = toDate(epochDay)
        return date.withDayOfMonth(if (date.dayOfMonth <= 15) 1 else 16).toEpochDay()
    }

    /** بداية الفترة حسب نوع التوزيع */
    fun periodStart(epochDay: Long, period: ye.qatledger.domain.model.ProfitPeriod): Long =
        when (period) {
            ye.qatledger.domain.model.ProfitPeriod.DAILY -> epochDay
            ye.qatledger.domain.model.ProfitPeriod.WEEKLY -> startOfWeek(epochDay)
            ye.qatledger.domain.model.ProfitPeriod.SEMI_MONTHLY -> startOfSemiMonth(epochDay)
            ye.qatledger.domain.model.ProfitPeriod.MONTHLY -> startOfMonth(epochDay)
        }

    /** نهاية الفترة (شاملة) */
    fun periodEnd(epochDay: Long, period: ye.qatledger.domain.model.ProfitPeriod): Long =
        when (period) {
            ye.qatledger.domain.model.ProfitPeriod.DAILY -> epochDay
            ye.qatledger.domain.model.ProfitPeriod.WEEKLY -> startOfWeek(epochDay) + 6
            ye.qatledger.domain.model.ProfitPeriod.SEMI_MONTHLY -> {
                val d = toDate(epochDay)
                if (d.dayOfMonth <= 15) toDate(startOfSemiMonth(epochDay)).withDayOfMonth(15).toEpochDay()
                else endOfMonth(epochDay)
            }
            ye.qatledger.domain.model.ProfitPeriod.MONTHLY -> endOfMonth(epochDay)
        }

    fun usesGregorianLabel(epochDay: Long): String =
        toDate(epochDay).format(DateTimeFormatter.ofPattern("yyyy-MM"))

    fun fromDate(date: LocalDate): Long = date.toEpochDay()

    fun nowDate(): LocalDate = Instant.now().atZone(zone).toLocalDate()
}
