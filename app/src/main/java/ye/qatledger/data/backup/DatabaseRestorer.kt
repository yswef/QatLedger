package ye.qatledger.data.backup


/**
 * واجهة صغيرة لتبديل ملف القاعدة بعد التحقق (تُنفَّذ في طبقة البيانات لا الواجهة).
 * التنفيذ B: تعليم "استعادة معلّقة" يستخدمها الإقلاع التالي — لا نحاول نسخ ملف
 * فوق قاعدة مفتوحة (يفسد الجداول). هذه الطريقة آمنة مع WAL ومضمونة على كل الأجهزة.
 */
interface DatabaseRestorer {
    fun stageRestore(zipPath: String): Result<Unit>
    fun applyPendingRestoreOnBoot(): Boolean
    fun closeForRestore()
    fun reopenAfterRestore()
}
