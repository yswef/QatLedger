package ye.qatledger.data.local.dao

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import ye.qatledger.data.local.entity.*

/** كل استعلامات قاعدة البيانات في ملف واحد مرتّب حسب الوحدة (16 DAO). */

// ── 1) الإعدادات ───────────────────────────────────────────────
@Dao
interface SettingsDao {
    @Query("SELECT value FROM app_settings WHERE key = :key")
    fun observeValue(key: String): Flow<String?>

    @Query("SELECT value FROM app_settings WHERE key = :key")
    suspend fun getValue(key: String): String?

    @Query("SELECT * FROM app_settings ORDER BY key")
    fun observeAll(): Flow<List<SettingsEntity>>

    @Upsert
    suspend fun upsert(entity: SettingsEntity)
}

// ── 2) الشركاء ────────────────────────────────────────────────
@Dao
interface PartnerDao {
    @Query("SELECT * FROM partners ORDER BY id")
    suspend fun allPartnersOnce(): List<PartnerEntity>

    @Query("SELECT * FROM partners ORDER BY CASE WHEN role='PARTNER' THEN 0 ELSE 1 END, id")
    fun observeAll(): Flow<List<PartnerEntity>>

    @Query("SELECT * FROM partners WHERE role = 'PARTNER' ORDER BY id")
    fun observePartners(): Flow<List<PartnerEntity>>

    @Query("SELECT * FROM partners WHERE role = 'PARTNER' ORDER BY id")
    suspend fun getPartners(): List<PartnerEntity>

    @Query("SELECT * FROM partners WHERE id = :id")
    fun observeById(id: Long): Flow<PartnerEntity?>

    @Query("SELECT * FROM partners WHERE id = :id")
    suspend fun getById(id: Long): PartnerEntity?

    @Insert
    suspend fun insert(entity: PartnerEntity): Long

    @Update
    suspend fun update(entity: PartnerEntity)
}

// ── 3) أسعار الصرف ────────────────────────────────────────────
@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rates ORDER BY effectiveDate DESC")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    @Query("SELECT * FROM exchange_rates WHERE effectiveDate <= :date ORDER BY effectiveDate DESC LIMIT 1")
    suspend fun latestAt(date: Long): ExchangeRateEntity?

    @Query("SELECT * FROM exchange_rates ORDER BY effectiveDate DESC LIMIT 1")
    suspend fun latest(): ExchangeRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExchangeRateEntity): Long
}

// ── 4) طرق الدفع والمحافظ ─────────────────────────────────────
@Dao
interface PaymentDao {
    @Query("SELECT * FROM payment_methods WHERE isActive = 1 ORDER BY sortOrder, id")
    suspend fun observeMethodsSnapshot(): List<PaymentMethodEntity>

    @Query("SELECT * FROM payment_methods WHERE isActive = 1 ORDER BY sortOrder, id")
    fun observeMethods(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE kind = :kind LIMIT 1")
    suspend fun methodOfKind(kind: ye.qatledger.domain.model.PaymentKind): PaymentMethodEntity?

    @Query("SELECT * FROM payment_methods WHERE id = :id")
    suspend fun methodById(id: Long): PaymentMethodEntity?

    @Insert
    suspend fun insertMethod(entity: PaymentMethodEntity): Long

    @Query("SELECT * FROM wallets ORDER BY id")
    fun observeWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY id")
    suspend fun wallets(): List<WalletEntity>

    @Insert
    suspend fun insertWallet(entity: WalletEntity): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN direction='IN' THEN amount ELSE -amount END),0) FROM wallet_transactions WHERE walletId = :walletId AND voidedAt IS NULL")
    fun observeWalletBalance(walletId: Long): Flow<Long>

    @Query("SELECT walletId, COALESCE(SUM(CASE WHEN direction='IN' THEN amount ELSE -amount END),0) AS balance FROM wallet_transactions WHERE voidedAt IS NULL GROUP BY walletId")
    fun observeAllBalances(): Flow<List<WalletBalanceRow>>

    @Query("SELECT walletId, COALESCE(SUM(CASE WHEN direction='IN' THEN amount ELSE -amount END),0) AS balance FROM wallet_transactions WHERE voidedAt IS NULL GROUP BY walletId")
    suspend fun balancesOnce(): List<WalletBalanceRow>

    @Query("SELECT * FROM wallet_transactions WHERE walletId = :walletId AND voidedAt IS NULL ORDER BY txnDate DESC, id DESC")
    fun observeTransactions(walletId: Long): Flow<List<WalletTransactionEntity>>

    @Insert
    suspend fun insertTransaction(entity: WalletTransactionEntity): Long

    @Query("UPDATE wallet_transactions SET voidedAt = :when_ WHERE refType = :refType AND refId = :refId")
    suspend fun voidByRef(refType: ye.qatledger.domain.model.TxnRefType, refId: Long, when_: Long)
}

data class WalletBalanceRow(val walletId: Long, val balance: Long)

// ── 5) الموردون/الرعويون ──────────────────────────────────────
@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers WHERE isActive = 1 ORDER BY name")
    fun observeActive(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY isActive DESC, name")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    fun observeById(id: Long): Flow<SupplierEntity?>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): SupplierEntity?

    @Query("SELECT * FROM suppliers WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): SupplierEntity?

    @Insert
    suspend fun insert(entity: SupplierEntity): Long

    @Update
    suspend fun update(entity: SupplierEntity)
}

// ── 6) المشتريات ──────────────────────────────────────────────
@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases WHERE voidedAt IS NULL ORDER BY purchaseDate DESC, id DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE voidedAt IS NULL AND purchaseDate = :date ORDER BY id DESC")
    fun observeByDate(date: Long): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :id")
    fun observeById(id: Long): Flow<PurchaseEntity?>

    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getById(id: Long): PurchaseEntity?

    @Query("SELECT * FROM purchases WHERE voidedAt IS NULL AND purchaseDate BETWEEN :from AND :to ORDER BY purchaseDate DESC, id DESC")
    fun observeRange(from: Long, to: Long): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE voidedAt IS NULL AND supplierId = :supplierId ORDER BY purchaseDate DESC")
    fun observeBySupplier(supplierId: Long): Flow<List<PurchaseEntity>>

    @Query("SELECT COALESCE(SUM(totalAmount),0) FROM purchases WHERE voidedAt IS NULL AND purchaseDate = :date")
    suspend fun totalForDate(date: Long): Long

    @Query("SELECT COALESCE(SUM(qalagiTotal),0) FROM purchases WHERE voidedAt IS NULL AND purchaseDate = :date")
    suspend fun qalagiForDate(date: Long): Int

    @Query("SELECT COUNT(*) FROM purchases WHERE invoiceNo LIKE :prefix || '%'")
    suspend fun countByInvoicePrefix(prefix: String): Int

    @Insert
    suspend fun insert(entity: PurchaseEntity): Long

    @Update
    suspend fun update(entity: PurchaseEntity)

    @Query("UPDATE purchases SET voidedAt = :when_, updatedAt = :when_ WHERE id = :id")
    suspend fun markVoided(id: Long, when_: Long)
}

@Dao
interface PurchaseLineDao {
    @Query("SELECT * FROM purchase_lines WHERE purchaseId = :purchaseId ORDER BY id")
    fun observeByPurchase(purchaseId: Long): Flow<List<PurchaseLineEntity>>

    @Query("SELECT * FROM purchase_lines WHERE purchaseId = :purchaseId ORDER BY id")
    suspend fun getByPurchase(purchaseId: Long): List<PurchaseLineEntity>

    @Query("SELECT COALESCE(SUM(lineTotal),0) FROM purchase_lines WHERE purchaseId = :purchaseId")
    suspend fun totalOf(purchaseId: Long): Long

    @Query("SELECT COALESCE(SUM(qalagiCount),0) FROM purchase_lines WHERE purchaseId = :purchaseId")
    suspend fun qalagiOf(purchaseId: Long): Int

    @Insert
    suspend fun insertAll(items: List<PurchaseLineEntity>)

    @Insert
    suspend fun insert(item: PurchaseLineEntity): Long

    @Query("DELETE FROM purchase_lines WHERE purchaseId = :purchaseId")
    suspend fun deleteByPurchase(purchaseId: Long)
}

// ── 7) المبيعات ───────────────────────────────────────────────
@Dao
interface SaleDao {
    @Query("SELECT * FROM sales WHERE voidedAt IS NULL ORDER BY saleDate DESC, id DESC")
    fun observeAll(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE voidedAt IS NULL AND saleDate = :date ORDER BY id")
    fun observeByDate(date: Long): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE voidedAt IS NULL AND saleDate BETWEEN :from AND :to ORDER BY saleDate")
    fun observeRange(from: Long, to: Long): Flow<List<SaleEntity>>

    @Query("SELECT COALESCE(SUM(amount),0) FROM sales WHERE voidedAt IS NULL AND saleDate = :date")
    suspend fun totalForDate(date: Long): Long

    @Query("SELECT COALESCE(SUM(amount),0) FROM sales WHERE voidedAt IS NULL AND saleDate BETWEEN :from AND :to")
    suspend fun totalBetween(from: Long, to: Long): Long

    @Query("SELECT COALESCE(SUM(amount),0) FROM sales s JOIN payment_methods p ON p.id = s.paymentMethodId WHERE s.voidedAt IS NULL AND s.saleDate = :date AND p.kind = 'CASH' AND s.isCredit = 0")
    suspend fun cashForDate(date: Long): Long

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getById(id: Long): SaleEntity?

    @Insert
    suspend fun insert(entity: SaleEntity): Long

    @Query("UPDATE sales SET voidedAt = :when_ WHERE id = :id")
    suspend fun markVoided(id: Long, when_: Long)
}

// ── 8) القات المتبقي ─────────────────────────────────────────
@Dao
interface StockDao {
    @Query("SELECT * FROM stock_counts WHERE countDate = :date")
    suspend fun getByDate(date: Long): StockCountEntity?

    @Query("SELECT * FROM stock_counts WHERE countDate = :date")
    fun observeByDate(date: Long): Flow<StockCountEntity?>

    @Query("SELECT * FROM stock_counts ORDER BY countDate DESC LIMIT 30")
    fun observeRecent(): Flow<List<StockCountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: StockCountEntity): Long

    @Query("SELECT * FROM stock_counts WHERE disposition = 'CARRY' AND countDate = :date")
    suspend fun carriedFrom(date: Long): StockCountEntity?
}

// ── 9) المصاريف ──────────────────────────────────────────────
@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expense_categories WHERE isActive = 1 ORDER BY sortOrder, id")
    fun observeCategories(): Flow<List<ExpenseCategoryEntity>>

    @Insert
    suspend fun insertCategory(entity: ExpenseCategoryEntity): Long

    @Query("SELECT * FROM expenses WHERE voidedAt IS NULL ORDER BY expenseDate DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE voidedAt IS NULL AND expenseDate = :date ORDER BY id")
    fun observeByDate(date: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE voidedAt IS NULL AND expenseDate = :date AND paidFromReserve = 0")
    suspend fun totalForDate(date: Long): Long

    @Query("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE voidedAt IS NULL AND expenseDate BETWEEN :from AND :to AND paidFromReserve = 0")
    suspend fun totalBetween(from: Long, to: Long): Long

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Insert
    suspend fun insert(entity: ExpenseEntity): Long

    @Query("UPDATE expenses SET voidedAt = :when_ WHERE id = :id")
    suspend fun markVoided(id: Long, when_: Long)
}

// ── 10) المديونيات ───────────────────────────────────────────
@Dao
interface DebtDao {
    @Query("SELECT * FROM debts WHERE direction = :direction AND status != 'VOID' ORDER BY (status='SETTLED'), dueDate IS NULL, dueDate")
    fun observeByDirection(direction: ye.qatledger.domain.model.DebtDirection): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): DebtEntity?

    @Query("SELECT * FROM debts WHERE supplierId = :supplierId AND direction = 'PAYABLE' AND status IN ('OPEN','PARTIAL') ORDER BY dueDate IS NULL, dueDate, id")
    suspend fun openPayablesOfSupplier(supplierId: Long): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE direction = 'RECEIVABLE' AND status IN ('OPEN','PARTIAL') ORDER BY id")
    suspend fun openReceivables(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE origin = :origin AND originId = :originId LIMIT 1")
    suspend fun findByOrigin(origin: ye.qatledger.domain.model.DebtOrigin, originId: Long): DebtEntity?

    @Query("SELECT COALESCE(SUM(amount - paidAmount),0) FROM debts WHERE direction = :direction AND status IN ('OPEN','PARTIAL')")
    fun observeOutstanding(direction: ye.qatledger.domain.model.DebtDirection): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount - paidAmount),0) FROM debts WHERE direction = :direction AND status IN ('OPEN','PARTIAL')")
    suspend fun outstanding(direction: ye.qatledger.domain.model.DebtDirection): Long

    @Query("SELECT COALESCE(SUM(amount - paidAmount),0) FROM debts WHERE direction = 'PAYABLE' AND status IN ('OPEN','PARTIAL') AND dueDate IS NOT NULL AND dueDate <= :date")
    suspend fun duePayables(date: Long): Long

    @Insert
    suspend fun insert(entity: DebtEntity): Long

    @Update
    suspend fun update(entity: DebtEntity)

    @Query("UPDATE debts SET status = 'VOID' WHERE id = :id")
    suspend fun markVoided(id: Long)
}

@Dao
interface DebtPaymentDao {
    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId AND voidedAt IS NULL ORDER BY paidAt DESC")
    fun observeByDebt(debtId: Long): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE voidedAt IS NULL ORDER BY paidAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<DebtPaymentEntity>>

    @Insert
    suspend fun insert(entity: DebtPaymentEntity): Long
}

// ── 11) رأس المال ودفتر الحقوق ───────────────────────────────
@Dao
interface CapitalDao {
    @Query("SELECT * FROM capital_contributions WHERE voidedAt IS NULL ORDER BY contributedAt DESC")
    fun observeAll(): Flow<List<CapitalContributionEntity>>

    @Query("SELECT * FROM capital_contributions WHERE partnerId = :partnerId AND voidedAt IS NULL ORDER BY contributedAt DESC")
    fun observeByPartner(partnerId: Long): Flow<List<CapitalContributionEntity>>

    @Query("SELECT COALESCE(SUM(amount),0) FROM capital_contributions WHERE voidedAt IS NULL")
    fun observeTotalCapital(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount),0) FROM capital_contributions WHERE partnerId = :partnerId AND voidedAt IS NULL")
    suspend fun sumByPartner(partnerId: Long): Long

    @Insert
    suspend fun insert(entity: CapitalContributionEntity): Long
}

@Dao
interface EquityDao {
    @Query("SELECT * FROM partner_equity_entries WHERE partnerId = :partnerId ORDER BY entryDate DESC, id DESC")
    fun observeByPartner(partnerId: Long): Flow<List<EquityEntryEntity>>

    @Query("SELECT * FROM partner_equity_entries ORDER BY entryDate, id")
    fun observeEntriesAll(): Flow<List<EquityEntryEntity>>

    @Query("SELECT partnerId, COALESCE(SUM(amountSigned),0) AS total FROM partner_equity_entries GROUP BY partnerId")
    fun observeBalances(): Flow<List<PartnerBalanceRow>>

    @Query("SELECT COALESCE(SUM(amountSigned),0) FROM partner_equity_entries WHERE partnerId = :partnerId")
    fun observeBalance(partnerId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountSigned),0) FROM partner_equity_entries WHERE partnerId = :partnerId AND entryType IN ('PROFIT_SHARE','LOSS_SHARE','DONATION','PENALTY')")
    fun observeProfitBalance(partnerId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountSigned),0) FROM partner_equity_entries WHERE partnerId = :partnerId AND entryType IN ('CAPITAL_IN','CAPITAL_DONATION','SETTLEMENT')")
    fun observeCapitalBalance(partnerId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountSigned),0) FROM partner_equity_entries WHERE partnerId = :partnerId AND entryType IN ('PROFIT_SHARE','LOSS_SHARE','DONATION','PENALTY')")
    suspend fun sumProfitByPartner(partnerId: Long): Long

    @Insert
    suspend fun insert(entity: EquityEntryEntity): Long

    @Insert
    suspend fun insertAll(items: List<EquityEntryEntity>)

    @Query("DELETE FROM partner_equity_entries WHERE refType = :refType AND refId = :refId")
    suspend fun deleteByRef(refType: String, refId: Long)
}

data class PartnerBalanceRow(val partnerId: Long, val total: Long)

// ── 12) السحوبات ─────────────────────────────────────────────
@Dao
interface DrawDao {
    @Query("SELECT * FROM draws WHERE status != 'VOID' ORDER BY requestedAt DESC, id DESC")
    fun observeAll(): Flow<List<DrawEntity>>

    @Query("SELECT * FROM draws WHERE partnerId = :partnerId AND status != 'VOID' ORDER BY requestedAt DESC")
    fun observeByPartner(partnerId: Long): Flow<List<DrawEntity>>

    @Query("SELECT * FROM draws WHERE status = 'PENDING_SIGNATURE' ORDER BY requestedAt DESC")
    fun observePending(): Flow<List<DrawEntity>>

    @Query("SELECT * FROM draws WHERE id = :id")
    fun observeById(id: Long): Flow<DrawEntity?>

    @Query("SELECT * FROM draws WHERE id = :id")
    suspend fun getById(id: Long): DrawEntity?

    @Query("SELECT COALESCE(SUM(amount),0) FROM draws WHERE partnerId = :partnerId AND status != 'VOID'")
    fun observeTotalByPartner(partnerId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount),0) FROM draws WHERE partnerId = :partnerId AND status = 'PENDING_SIGNATURE'")
    suspend fun pendingTotal(partnerId: Long): Long

    @Query("SELECT COUNT(*) FROM draws WHERE status = 'PENDING_SIGNATURE'")
    fun observePendingCount(): Flow<Int>

    @Insert
    suspend fun insert(entity: DrawEntity): Long

    @Update
    suspend fun update(entity: DrawEntity)

    @Query("UPDATE draws SET status = 'VOID', voidedAt = :when_ WHERE id = :id")
    suspend fun markVoided(id: Long, when_: Long)
}

// ── 13) التوزيع والإقفال ─────────────────────────────────────
@Dao
interface DistributionDao {
    @Query("SELECT * FROM profit_distributions ORDER BY periodStart DESC, id DESC")
    fun observeAll(): Flow<List<ProfitDistributionEntity>>

    @Query("SELECT * FROM profit_distributions WHERE id = :id")
    suspend fun getById(id: Long): ProfitDistributionEntity?

    @Insert
    suspend fun insert(entity: ProfitDistributionEntity): Long

    @Query("SELECT COALESCE(SUM(netProfit),0) FROM profit_distributions")
    suspend fun totalDistributed(): Long
}

@Dao
interface ClosureDao {
    @Query("SELECT * FROM daily_closures ORDER BY closeDate DESC")
    fun observeAll(): Flow<List<DailyClosureEntity>>

    @Query("SELECT * FROM daily_closures WHERE closeDate = :date")
    fun observeByDate(date: Long): Flow<DailyClosureEntity?>

    @Query("SELECT * FROM daily_closures WHERE closeDate = :date")
    suspend fun getByDate(date: Long): DailyClosureEntity?

    @Query("SELECT * FROM daily_closures WHERE closeDate BETWEEN :from AND :to ORDER BY closeDate")
    fun observeRange(from: Long, to: Long): Flow<List<DailyClosureEntity>>

    @Query("SELECT * FROM daily_closures ORDER BY closeDate DESC LIMIT 14")
    fun observeRecent(): Flow<List<DailyClosureEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: DailyClosureEntity): Long
}

// ── 14) العقد ────────────────────────────────────────────────
@Dao
interface ContractDao {
    @Query("SELECT * FROM contract_versions ORDER BY versionNo DESC")
    fun observeVersions(): Flow<List<ContractVersionEntity>>

    @Query("SELECT * FROM contract_versions ORDER BY versionNo DESC LIMIT 1")
    suspend fun latest(): ContractVersionEntity?

    @Query("SELECT COALESCE(MAX(versionNo),0) FROM contract_versions")
    suspend fun maxVersion(): Int

    @Insert
    suspend fun insertVersion(entity: ContractVersionEntity): Long

    @Query("SELECT * FROM contract_signatures WHERE contractVersionId = :versionId")
    fun observeSignatures(versionId: Long): Flow<List<ContractSignatureEntity>>

    @Query("SELECT * FROM contract_signatures WHERE contractVersionId = :versionId")
    suspend fun signaturesOnce(versionId: Long): List<ContractSignatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignature(entity: ContractSignatureEntity): Long

    /** بعد أول توقيع: يُقفل كل توقيعات النسخة (العقد لا يتغير بعدها) */
    @Query("UPDATE contract_signatures SET isLocked = 1 WHERE contractVersionId = :versionId")
    suspend fun lockSignatures(versionId: Long)

    /** هل هذه النسخة موقّعة (مقفلة)؟ */
    @Query("SELECT COUNT(*) FROM contract_signatures WHERE contractVersionId = :versionId AND isLocked = 1")
    suspend fun lockedCount(versionId: Long): Int

    @Query("SELECT * FROM contract_versions WHERE id = :id")
    suspend fun versionById(id: Long): ContractVersionEntity?
}

// ── 15) سجل التدقيق ─────────────────────────────────────────
@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC LIMIT 300")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_log WHERE entity = :entity ORDER BY createdAt DESC LIMIT 200")
    fun observeByEntity(entity: String): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insert(entity: AuditLogEntity): Long

    @Query("SELECT COUNT(*) FROM audit_log")
    fun observeCount(): Flow<Int>
}

// ── 16) المرفقات والنسخ الاحتياطي ────────────────────────────
@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY id")
    fun observeByOwner(ownerType: ye.qatledger.domain.model.AttachOwner, ownerId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :id")
    suspend fun getById(id: Long): AttachmentEntity?

    @Insert
    suspend fun insert(entity: AttachmentEntity): Long

    @Query("SELECT * FROM attachments ORDER BY id")
    suspend fun all(): List<AttachmentEntity>
}

@Dao
interface BackupLogDao {
    @Query("SELECT * FROM backup_log ORDER BY createdAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<BackupLogEntity>>

    @Insert
    suspend fun insert(entity: BackupLogEntity): Long
}

// ── 15) الأسواق ───────────────────────────────────────────────
@Dao
interface MarketDao {
    @Query("SELECT * FROM markets ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<MarketEntity>>

    @Query("SELECT * FROM markets WHERE isActive = 1 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<MarketEntity>>

    @Query("SELECT * FROM markets WHERE isActive = 1 ORDER BY sortOrder, id")
    suspend fun activeOnce(): List<MarketEntity>

    @Query("SELECT * FROM markets ORDER BY id")
    suspend fun allOnce(): List<MarketEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: MarketEntity): Long

    @Update
    suspend fun update(entity: MarketEntity)

    @Query("UPDATE markets SET isActive = :active WHERE id = :id")
    suspend fun setActive(id: Long, active: Boolean)
}

// ── 16) مساهمات الشركاء ───────────────────────────────────────
@Dao
interface ContributionDao {
    @Query("SELECT * FROM partner_contributions WHERE voidedAt IS NULL ORDER BY contributionDate DESC, id DESC")
    fun observeAll(): Flow<List<PartnerContributionEntity>>

    @Query("SELECT * FROM partner_contributions WHERE partnerId = :partnerId AND voidedAt IS NULL ORDER BY contributionDate DESC, id DESC")
    fun observeByPartner(partnerId: Long): Flow<List<PartnerContributionEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN isValued = 1 THEN value ELSE 0 END),0) FROM partner_contributions WHERE voidedAt IS NULL")
    fun observeValuedTotal(): Flow<Long>

    @Insert
    suspend fun insert(entity: PartnerContributionEntity): Long

    @Query("UPDATE partner_contributions SET voidedAt = :at WHERE id = :id")
    suspend fun softDelete(id: Long, at: Long)
}

// ── 17) أدوار الشركاء ─────────────────────────────────────────
@Dao
interface RoleDao {
    @Query("SELECT * FROM partner_roles ORDER BY partnerId, id")
    fun observeAll(): Flow<List<PartnerRoleEntity>>

    @Query("SELECT * FROM partner_roles WHERE partnerId = :partnerId ORDER BY id")
    fun observeByPartner(partnerId: Long): Flow<List<PartnerRoleEntity>>

    @Insert
    suspend fun insert(entity: PartnerRoleEntity): Long

    @Query("DELETE FROM partner_roles WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM partner_roles ORDER BY partnerId, id")
    suspend fun allOnce(): List<PartnerRoleEntity>
}

// ── 18) ملاحق العقد ──────────────────────────────────────────
@Dao
interface AmendmentDao {
    @Query("SELECT * FROM contract_amendments WHERE contractVersionId = :versionId ORDER BY id")
    fun observe(versionId: Long): Flow<List<ContractAmendmentEntity>>

    @Insert
    suspend fun insert(entity: ContractAmendmentEntity): Long

    @Query("UPDATE contract_amendments SET signaturesJson = :json WHERE id = :id")
    suspend fun setSignatures(id: Long, json: String)
}
