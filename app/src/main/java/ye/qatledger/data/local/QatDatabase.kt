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
        BackupLogEntity::class,
        ye.qatledger.data.local.entity.MarketEntity::class,
        ye.qatledger.data.local.entity.PartnerContributionEntity::class,
        ye.qatledger.data.local.entity.PartnerRoleEntity::class,
        ye.qatledger.data.local.entity.ContractAmendmentEntity::class
    ],
    version = 2,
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
    abstract fun marketDao(): MarketDao
    abstract fun contributionDao(): ContributionDao
    abstract fun roleDao(): RoleDao
    abstract fun amendmentDao(): AmendmentDao

    companion object {
        const val NAME = "qatledger.db"
        const val SCHEMA_VERSION = 2

        /**
         * هجرة 1 → 2: جداول الأسواق ومساهمات الشركاء وأدوارهم وملاحق العقد،
         * وأعمدة جديدة على daily_closures و contract_signatures.
         * لا حذف لأي بيانات موجودة.
         */
        /**
         * ترقية 1→2. آمنة للتشغيل المتكرر (IF NOT EXISTS) وتتخطى الأعمدة الموجودة مسبقاً،
         * لأن قواعد v1 في الأجهزة القديمة قد تكون أُنشئت بنسخة schema مختلفة قليلاً.
         */
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            private fun addColumn(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String, column: String, ddl: String) {
                val exists = db.query("PRAGMA table_info(`$table`)").use { c ->
                    var found = false
                    val nameIdx = c.getColumnIndex("name")
                    while (c.moveToNext()) if (c.getString(nameIdx) == column) { found = true; break }
                    found
                }
                if (!exists) db.execSQL("ALTER TABLE `$table` ADD COLUMN $ddl")
            }

            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS `markets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `region` TEXT, `note` TEXT, `isActive` INTEGER NOT NULL DEFAULT 1, `sortOrder` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL DEFAULT 0)""")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_markets_name` ON `markets` (`name`)")

                db.execSQL("""CREATE TABLE IF NOT EXISTS `partner_contributions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `partnerId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT, `value` INTEGER NOT NULL DEFAULT 0, `isValued` INTEGER NOT NULL DEFAULT 0, `countsTowardCapital` INTEGER NOT NULL DEFAULT 0, `contributionDate` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL DEFAULT 0, `voidedAt` INTEGER, FOREIGN KEY(`partnerId`) REFERENCES `partners`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_contributions_partnerId` ON `partner_contributions` (`partnerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_contributions_contributionDate` ON `partner_contributions` (`contributionDate`)")

                db.execSQL("""CREATE TABLE IF NOT EXISTS `partner_roles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `partnerId` INTEGER NOT NULL, `role` TEXT NOT NULL, `title` TEXT, `description` TEXT, `participation` TEXT NOT NULL, `profitSharePercent` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`partnerId`) REFERENCES `partners`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_roles_partnerId` ON `partner_roles` (`partnerId`)")

                db.execSQL("""CREATE TABLE IF NOT EXISTS `contract_amendments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `contractVersionId` INTEGER NOT NULL, `body` TEXT NOT NULL, `createdByPartnerId` INTEGER, `createdAt` INTEGER NOT NULL DEFAULT 0, `signaturesJson` TEXT NOT NULL, FOREIGN KEY(`contractVersionId`) REFERENCES `contract_versions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_contract_amendments_contractVersionId` ON `contract_amendments` (`contractVersionId`)")

                // أعمدة جديدة على لقطات الإقفال
                addColumn(db, "daily_closures", "marketId", "`marketId` INTEGER")
                addColumn(db, "daily_closures", "marketName", "`marketName` TEXT")

                // توقيع بالرسم داخل العقد (SVG/JSON لخط الإصبع)
                addColumn(db, "contract_signatures", "drawnSign", "`drawnSign` TEXT")
                addColumn(db, "contract_signatures", "isLocked", "`isLocked` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_contract_signatures_contractVersionId_partnerId` ON `contract_signatures` (`contractVersionId`, `partnerId`)")
                addColumn(db, "draws", "drawnSign", "`drawnSign` TEXT")
            }
        }

        /**
         * فتح القاعدة. قبل الفتح نتحقق من وجود استعادة معلّقة (ملف ZIP تم التحقق منه):
         * نستبدل ملف القاعدة ثم نفتح — لا ننسخ فوق قاعدة مفتوحة أبداً (يُفسد WAL).
         */
        fun build(context: Context): QatDatabase {
            ye.qatledger.data.backup.PendingFileRestorer(context.filesDir).applyPendingRestoreOnBoot()
            return Room.databaseBuilder(context, QatDatabase::class.java, NAME)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
