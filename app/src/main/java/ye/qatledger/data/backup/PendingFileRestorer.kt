package ye.qatledger.data.backup

import ye.qatledger.data.local.QatDatabase
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * تنفيذ استعادة النسخة الاحتياطية على مستوى ملفات القاعدة.
 *
 * لماذا هذا الملف منفصل؟
 *  • يُنفَّذ **قبل** فتح Room (لا يمكن نسخ ملف فوق قاعدة مفتوحة).
 *  • يُنفَّذ بعد التحقق من checksum وSQLite header (في BackupManager.validate).
 *  • يحتفظ بنسخة أمان من القاعدة الحالية قبل أي استبدال.
 */
class PendingFileRestorer(private val filesDir: File) : DatabaseRestorer {

    private val dbFile = File(filesDir, "databases/${QatDatabase.NAME}")
    private val pendingZip = File(filesDir, "restore.zip")
    private val flag = File(filesDir, "restore.pending")

    /** يجهّز الملف للأقلاع القادم (بعد التحقق من البصمة) */
    override fun stageRestore(zipPath: String): Result<Unit> = runCatching {
        File(zipPath).copyTo(pendingZip, overwrite = true)
        flag.writeText(System.currentTimeMillis().toString())
    }

    /**
     * يُنفَّذ من QatDatabase.build قبل Room.databaseBuilder.
     * يُعيد true إذا استُبدلت القاعدة فعلاً.
     */
    override fun applyPendingRestoreOnBoot(): Boolean {
        if (!pendingZip.exists() || !flag.exists()) return false
        return runCatching {
            val backupDir = File(filesDir, "backups").apply { mkdirs() }
            if (dbFile.exists()) {
                dbFile.copyTo(File(backupDir, "pre-restore-${System.currentTimeMillis()}.db"), overwrite = true)
            }
            dbFile.parentFile?.mkdirs()

            var replaced = false
            ZipInputStream(pendingZip.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "qatledger.db") {
                        FileOutputStream(dbFile).use { out -> zip.copyTo(out) }
                        replaced = true
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            if (!replaced) error("النسخة لا تحتوي ملف قاعدة البيانات")

            // إزالة جريدة WAL القديمة حتى لا تُطبَّق فوق القاعدة الجديدة
            listOf("-wal", "-shm").forEach { suffix ->
                File(dbFile.path + suffix).takeIf { it.exists() }?.delete()
            }
            pendingZip.delete()
            flag.delete()
            true
        }.getOrDefault(false)
    }

    override fun closeForRestore() { /* تُغلق القاعدة بإعادة تشغيل العملية */ }

    override fun reopenAfterRestore() { /* يفتحها الإقلاع التالي عبر QatDatabase.build */ }
}
