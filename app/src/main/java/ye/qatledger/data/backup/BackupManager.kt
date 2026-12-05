package ye.qatledger.data.backup

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import ye.qatledger.data.local.QatDatabase

/**
 * نسخ احتياطي محلي (تصدير/استيراد) — ملف ZIP واحد يحتوي:
 *  • qatledger.db  (نسخة متسقة بعد VACUUM INTO)
 *  • manifest.json (إصدار المخطط، التاريخ، checksum)
 *
 * الأمان:
 *  • الاستيراد يتحقق من checksum وSQLite header قبل لمس القاعدة.
 *  • يُنشأ ملف أمان من القاعدة الحالية قبل أي استبدال (rollback يدوي).
 */
class BackupManager(
    private val context: Context,
    private val db: QatDatabase
) {

    data class BackupInfo(
        val fileName: String,
        val path: String,
        val bytes: Long,
        val checksum: String,
        val createdAt: Long
    )

    /** مجلد النسخ داخل مساحة التطبيق الخاصة (ليس على التخزين العام) */
    fun backupDir(): File = File(context.filesDir, "backups").apply { mkdirs() }

    /** تصدير نسخة — يعيد معلوماتها، أو null عند الفشل */
    fun export(): BackupInfo? = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = "qatledger-$stamp.zip"
        val outFile = File(backupDir(), name)

        // نسخة متسقة من القاعدة عبر VACUUM INTO (لا تُقلَّد ملفات WAL)
        val tmpDb = File(context.cacheDir, "export.db")
        if (tmpDb.exists()) tmpDb.delete()
        db.openHelper.writableDatabase.execSQL("VACUUM INTO '${tmpDb.absolutePath}'")

        val checksum = sha256(tmpDb.readBytes())
        ZipOutputStream(outFile.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("qatledger.db"))
            tmpDb.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("manifest.json"))
            val manifest = """{"schemaVersion":${QatDatabase.SCHEMA_VERSION},"createdAt":${System.currentTimeMillis()},"checksum":"$checksum","app":"QatLedger"}"""
            zip.write(manifest.toByteArray())
            zip.closeEntry()
        }
        tmpDb.delete()
        BackupInfo(name, outFile.absolutePath, outFile.length(), checksum, System.currentTimeMillis())
    }.getOrNull()

    /** التحقق من صحة ملف نسخة قبل الاستيراد — بلا أي كتابة */
    fun validate(zipFile: File): Result<String> = runCatching {
        var foundChecksum: String? = null
        var dbBytes: ByteArray? = null
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val bytes = zip.readBytes()
                when (entry.name) {
                    "qatledger.db" -> dbBytes = bytes
                    "manifest.json" -> foundChecksum = Regex("\"checksum\"\\s*:\\s*\"([a-f0-9]+)\"")
                        .find(String(bytes))?.groupValues?.get(1)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val body = dbBytes ?: error("الملف لا يحتوي قاعدة بيانات")
        val actual = sha256(body)
        if (foundChecksum != null && foundChecksum != actual) error("checksum غير مطابق — الملف تالف أو معدَّل")
        if (body.size < 16) error("الملف صغير جداً")
        if (!String(body.copyOfRange(0, 16)).startsWith("SQLite format 3")) error("الملف ليس قاعدة SQLite صالحة")
        actual
    }.mapCatching { it }

    /** نسخة أمان سريعة من القاعدة الحالية قبل الاستيراد */
    fun safetyCopy(): File? = runCatching {
        val target = File(backupDir(), "before-import-${System.currentTimeMillis()}.db")
        db.openHelper.writableDatabase.execSQL("VACUUM INTO '${target.absolutePath}'")
        target
    }.getOrNull()

    /** يجهّز الاستعادة للأقلاع القادم بعد التحقق من البصمة */
    fun stageRestore(verifiedZip: File): Result<Unit> =
        PendingFileRestorer(context.filesDir).stageRestore(verifiedZip.absolutePath)

    fun listBackups(): List<File> =
        backupDir().listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

    companion object {
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
