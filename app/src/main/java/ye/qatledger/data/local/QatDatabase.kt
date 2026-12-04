package ye.qatledger.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ye.qatledger.data.local.dao.*
import ye.qatledger.data.local.entity.*

/**
 * قاعدة البيانات المحلية الوحيدة. 25 جدولاً، 21 DAO.
 * لا يوجد أي اتصال شبكي — كل البيانات تبقى في ملف SQLite على الجهاز.
 *
 * سياسة الهجرة: أي تغيير في المخطط يمرّ بـ Migration صريحة.
 * لا نستخدم fallbackToDestructiveMigration أبداً في تطبيق مالي.
 */
@Database(
    entities = [
        SettingsEntity::class,
        PartnerEntity::class,
        ExchangeRateEntity::class,
        PaymentMethodEntity::class,
        WalletEntity::class,
        WalletTransactionEntity::class,
        SupplierEntity::class,
        PurchaseEntity::class,
        PurchaseLineEntity::class,
        SaleEntity::class,
        StockCountEntity::class,
        ExpenseCategoryEntity::class,
        ExpenseEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        AttachmentEntity::class,
        CapitalContributionEntity::class,
        EquityEntryEntity::class,
        DrawEntity::class,
        ProfitDistributionEntity::class,
        DailyClosureEntity::class,
        ContractVersionEntity::class,
        ContractSignatureEntity::class,
        AuditLogEntity::class,
        BackupLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class QatDatabase : RoomDatabase() {

    abstract fun settingsDao(): SettingsDao
    abstract fun partnerDao(): PartnerDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun paymentDao(): PaymentDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun purchaseLineDao(): PurchaseLineDao
    abstract fun saleDao(): SaleDao
    abstract fun stockDao(): StockDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun debtDao(): DebtDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun capitalDao(): CapitalDao
    abstract fun equityDao(): EquityDao
    abstract fun drawDao(): DrawDao
    abstract fun distributionDao(): DistributionDao
    abstract fun closureDao(): ClosureDao
    abstract fun contractDao(): ContractDao
    abstract fun auditDao(): AuditDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun backupLogDao(): BackupLogDao

    companion object {
        const val NAME = "qatledger.db"
        const val SCHEMA_VERSION = 1

        /**
         * فتح القاعدة. قبل الفتح نتحقق من وجود استعادة معلّقة (ملف ZIP تم التحقق منه):
         * نستبدل ملف القاعدة ثم نفتح — لا ننسخ فوق قاعدة مفتوحة أبداً (يُفسد WAL).
         */
        fun build(context: Context): QatDatabase {
            ye.qatledger.data.backup.PendingFileRestorer(context.filesDir).applyPendingRestoreOnBoot()
            return Room.databaseBuilder(context, QatDatabase::class.java, NAME)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
