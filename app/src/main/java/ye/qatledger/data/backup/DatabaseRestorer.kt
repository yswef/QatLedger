package ye.qatledger.data.backup

import ye.qatledger.data.local.QatDatabase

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

/** تنفيذ يعتمد على نسخ ملفات القاعدة عند الإقلاع التالي */
class PendingFileRestorer(private val filesDir: java.io.File) : DatabaseRestorer {

    override fun stageRestore(zipPath: String): Result<Unit> = runCatching {
        val flag = java.io.File(filesDir, "restore.pending")
        java.io.File(zipPath).copyTo(java.io.File(filesDir, "restore.zip"), overwrite = true)
        flag.writeText(zipPath)
    }

    /**
     * يُنفَّذ قبل فتح Room: إن وُجد ملف استعادة صالح، نستبدل قاعدة البيانات.
     * يُعيد true إذا حدث استبدال (لتسجيله في سجل التدقيق بعد الفتح).
     */
    override fun applyPendingRestoreOnBoot(): Boolean {
        val flag = java.io.File(filesDir, "restore.pending")
        val zip = java.io.File(filesDir, "restore.zip")
        if (!flag.exists() || !zip.exists()) return false
        return runCatching {
            val target = java.io.File(filesDir, "databases/${QatDatabase.NAME}")
            target.parentFile?.mkdirs()
            // احتياط من الحالة الحالية أولاً
            if (target.exists()) {
                target.copyTo(java.io.File(filesDir, "backups/pre-restore-${System.currentTimeMillis()}.db"), overwrite = true)
            }
            java.util.zip.ZipInputStream(zip.inputStream().buffered()).use { z ->
                var entry = z.nextEntry
                while (entry != null) {
                    if (entry.name == "qatledger.db") {
                        target.outputStream().use { out -> z.copyTo(out) }
                        break
                    }
                    z.closeEntry()
                    entry = z.nextEntry
                }
            }
            // حذف ملفات WAL/SHM القديمة حتى لا تُطبَّق فوق القاعدة الجديدة
            listOf("-wal", "-shm").forEach { suffix ->
                java.io.File(target.path + suffix).takeIf { it.exists() }?.delete()
            }
            flag.delete(); zip.delete()
            true
        }.getOrDefault(false)
    }

    override fun closeForRestore() { /* لا شيء: القاعدة تُغلق مع العملية */ }
    override fun reopenAfterRestore() { /* يفتحها الإقلاع التالي تلقائياً */ }
}
