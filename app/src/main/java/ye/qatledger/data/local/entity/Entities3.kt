package ye.qatledger.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ye.qatledger.domain.model.*

/**
 * الكيانات (3/3): رأس المال، دفتر حقوق الملكية، السحوبات، توزيع الأرباح،
 * إقفال اليوم، العقد وتوقيعاته، سجل التدقيق، وسجل النسخ الاحتياطي.
 */

// ────────────────────────────────────────────────────────────────
// 17) capital_contributions — رأس المال الأولي والإضافي والتبرعات
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "capital_contributions",
    foreignKeys = [
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"],
            childColumns = ["partnerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("partnerId"), Index("contributedAt")]
)
data class CapitalContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerId: Long,
    val amount: Long,
    val source: ContributionSource = ContributionSource.INITIAL,
    val contributedAt: Long,
    val note: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 18) partner_equity_entries — دفتر حقوق الملكية
//     المصدر الوحيد لحساب رصيد أي شريك (لا أعمدة أرصدة مخزنة)
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "partner_equity_entries",
    foreignKeys = [
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"],
            childColumns = ["partnerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("partnerId", "entryDate"), Index("refType", "refId"), Index("entryType")]
)
data class EquityEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerId: Long,
    val entryType: EquityEntryType,
    val amountSigned: Long,
    val refType: String? = null,
    val refId: Long? = null,
    val entryDate: Long,
    val note: String? = null,
    val createdAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 19) draws — السحوبات/التحويلات + الحالة + التوقيع + مرفق اختياري
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "draws",
    foreignKeys = [
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"],
            childColumns = ["partnerId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("partnerId", "status"), Index("status")]
)
data class DrawEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerId: Long,
    val amount: Long,
    val drawType: DrawType = DrawType.CASH,
    val paymentMethodId: Long? = null,
    val status: DrawStatus = DrawStatus.PENDING_SIGNATURE,
    val requestedAt: Long,
    val approvedAt: Long? = null,
    val signedAt: Long? = null,
    val signatureHash: String? = null,
    val attachmentId: Long? = null,
    val note: String? = null,
    val referenceNo: String? = null,
    /** توقيع الشريك بخط يده على إيصال السحب */
    val drawnSign: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 20) profit_distributions — لقطة توزيع (يومي أو فترة)
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "profit_distributions", indices = [Index("periodType", "periodStart")])
data class ProfitDistributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodType: ProfitPeriod,
    val periodStart: Long,
    val periodEnd: Long,
    val grossSales: Long,
    val cogs: Long,
    val expensesTotal: Long,
    val reserveTopup: Long,
    val netProfit: Long,
    val distributable: Long,
    val perPartnerShare: Long,
    val remainder: Long,
    val partnerCount: Int,
    val closedAt: Long
)

// ────────────────────────────────────────────────────────────────
// 21) daily_closures — إقفال اليوم: لقطة غير قابلة للتعديل
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "daily_closures", indices = [Index(value = ["closeDate"], unique = true)])
data class DailyClosureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val closeDate: Long,
    val openingCash: Long,
    val cashSalesTotal: Long,
    val walletSalesTotal: Long,
    val creditSalesTotal: Long,
    val purchasesTotal: Long,
    val expensesTotal: Long,
    val remainingQatValue: Long,
    val remainingQatDisposition: StockDisposition,
    val cogs: Long,
    val reserveBefore: Long,
    val reserveTopup: Long,
    val reserveAfter: Long,
    val grossProfit: Long,
    val netProfit: Long,
    val distributionId: Long,
    val perPartnerShare: Long,
    val remainder: Long,
    val reportSnapshot: String,
    val isLocked: Boolean = true,
    val closedAt: Long,
    /** السوق الذي عُمل فيه هذا اليوم (اختياري) */
    val marketId: Long? = null,
    val marketName: String? = null
)

// ────────────────────────────────────────────────────────────────
// 22) contract_versions — نسخ عقد الشراكة المولّدة آلياً
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "contract_versions", indices = [Index(value = ["versionNo"], unique = true)])
data class ContractVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionNo: Int,
    val payloadJson: String,
    val hash: String,
    val city: String = "صنعاء",
    val generatedAt: Long
)

// ────────────────────────────────────────────────────────────────
// 23) contract_signatures — توقيع كل شريك على نسخة العقد
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "contract_signatures",
    foreignKeys = [
        ForeignKey(
            entity = ContractVersionEntity::class,
            parentColumns = ["id"],
            childColumns = ["contractVersionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"],
            childColumns = ["partnerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["contractVersionId", "partnerId"], unique = true)]
)
data class ContractSignatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractVersionId: Long,
    val partnerId: Long,
    val signedAt: Long,
    val method: ContractSignMethod,
    val hash: String,
    /** خط الإصبع المرسوم (مسار نقطي مُرمَّز) — يظهر داخل نسخة العقد */
    val drawnSign: String? = null,
    /** بعد أول توقيع: يُقفل العقد ولا يُعاد توليده أو تعديله */
    val isLocked: Boolean = false
)

// ────────────────────────────────────────────────────────────────
// 24) audit_log — سجل تدقيق لا يُحذف منه شيء
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "audit_log", indices = [Index("createdAt"), Index("entity")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entity: String,
    val entityId: Long?,
    val action: AuditAction,
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val actor: String = "ACCOUNTANT",
    val createdAt: Long
)

// ────────────────────────────────────────────────────────────────
// 25) backup_log — تصدير/استيراد النسخ الاحتياطية
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "backup_log")
data class BackupLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val fileName: String,
    val checksumSha256: String,
    val schemaVersion: Int,
    val bytes: Long,
    val createdAt: Long,
    val status: String = "OK"
)
