package ye.qatledger.core.di

import android.content.Context
import androidx.room.withTransaction
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.seed.SeedData
import ye.qatledger.data.repository.*
import ye.qatledger.domain.usecase.OperationsUseCases

/**
 * حاوية التبعيات اليدوية (بدون Hilt):
 * أقل تعقيداً، أسرع ترجمة، ونقاط فشل أقل. كل مستودع/حالة استخدام يُنشأ مرة واحدة.
 *
 * ترتيب التهيئة: database → seed → repositories → usecases
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: QatDatabase = QatDatabase.build(appContext)

    val settings: SettingsRepository by lazy { SettingsRepository(database) }
    val partners: PartnerRepository by lazy { PartnerRepository(database, settings) }
    val dashboard: DashboardRepository by lazy { DashboardRepository(database, settings) }
    val ledger: ye.qatledger.data.repository.LedgerRepository by lazy { ye.qatledger.data.repository.LedgerRepository(database) }
    val reports: ye.qatledger.data.repository.ReportsRepository by lazy {
        ye.qatledger.data.repository.ReportsRepository(database, partners)
    }
    val contracts: ye.qatledger.data.repository.ContractRepository by lazy {
        ye.qatledger.data.repository.ContractRepository(database, settings, audit)
    }
    val audit: ye.qatledger.data.repository.AuditRepository by lazy { ye.qatledger.data.repository.AuditRepository(database) }

    /** حالات الاستخدام اليومية (شراء/بيع/مصروف/سحب/إقفال) — تُبنى في المرحلة التالية */
    val operations: OperationsUseCases by lazy { OperationsUseCases(database, settings, audit) }
    val closeDay: ye.qatledger.domain.usecase.CloseDayUseCase by lazy {
        ye.qatledger.domain.usecase.CloseDayUseCase(database, settings, audit)
    }

    /** النسخ الاحتياطي المحلي (ZIP + checksum) */
    val backup: ye.qatledger.data.backup.BackupManager by lazy {
        ye.qatledger.data.backup.BackupManager(appContext, database)
    }

    /** قفل PIN/بصمة */
    val pinManager: ye.qatledger.data.security.PinManager by lazy {
        ye.qatledger.data.security.PinManager(appContext, settings)
    }

    /** مرفقات المستندات (صور) داخل مساحة التطبيق */
    fun attachmentsDir(): java.io.File = java.io.File(appContext.filesDir, "attachments").apply { mkdirs() }

    /** حفظ مرفق مستند مرتبط بعملية (سحب/فاتورة) */
    suspend fun saveAttachment(owner: ye.qatledger.domain.model.AttachOwner, ownerId: Long, file: java.io.File) {
        database.attachmentDao().insert(
            ye.qatledger.data.local.entity.AttachmentEntity(
                ownerType = owner,
                ownerId = ownerId,
                relativePath = file.name,
                mime = "image/jpeg",
                sizeBytes = file.length(),
                createdAt = System.currentTimeMillis()
            )
        )
        audit.log(entity = "attachment", entityId = ownerId, action = ye.qatledger.domain.model.AuditAction.CREATE, after = "إضافة مستند ${file.name}")
    }

    fun attachmentPath(att: ye.qatledger.data.local.entity.AttachmentEntity): String =
        java.io.File(attachmentsDir(), att.relativePath).absolutePath

    /** يُنفَّذ مرة واحدة من Application.onCreate على خيط خلفي */
    suspend fun initialize() {
        val now = System.currentTimeMillis()
        val today = ye.qatledger.core.time.DateUtils.today()
        SeedData.seedIfNeeded(database, now, today)
        // إن كان اليوم لم يُقفل، نبقى على بيانات مفتوحة؛ الإقفال يدوي بقرار المحاسب
    }

    /** تنفيذ عدة عمليات في معاملة واحدة (يُستخدم في الإقفال والاستيراد) */
    suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction { block() }
}
