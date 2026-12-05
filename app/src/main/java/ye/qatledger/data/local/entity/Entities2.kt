package ye.qatledger.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ye.qatledger.domain.model.*

/**
 * الكيانات (2/3): الموردون/الرعويون، المشتريات وبنودها، المبيعات، القات المتبقي،
 * المصاريف وتصنيفاتها، المديونيات وسداداتها، المرفقات.
 */

// ────────────────────────────────────────────────────────────────
// 7) suppliers — الرعويون والموردون + تقييم يدوي اختياري
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "suppliers", indices = [Index("name"), Index("isActive")])
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val region: String? = null,
    val phone: String? = null,
    val supplierType: SupplierType = SupplierType.RAAWI,
    val qatTypes: List<String> = emptyList(),
    val ratingManual: Int? = null,
    val note: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 8) purchases — فاتورة شراء القات (رأس الفاتورة)
//    القرار: فاتورة الشراء اليومية تخص القات فقط
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("purchaseDate"), Index("supplierId"), Index(value = ["invoiceNo"], unique = true)]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNo: String,
    val supplierId: Long,
    val purchaseDate: Long,
    val qalagiTotal: Int,
    val totalAmount: Long,
    val paidAmount: Long = 0,
    val dueAmount: Long = 0,
    val paymentMethodId: Long? = null,
    val note: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 9) purchase_lines — بند لكل نوع قات داخل الفاتورة
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "purchase_lines",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("purchaseId"), Index("purchaseId", "qatType")]
)
data class PurchaseLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val qatType: String,
    val qalagiCount: Int,
    val unitPrice: Long,
    val lineTotal: Long
)

// ────────────────────────────────────────────────────────────────
// 10) sales — مبيعات اليوم (مجمّعة) + إمكانية التفصيل لكل رعوي
//     القرار الذي اخترته: كاش اليوم فقط + سطر مبيعات
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "sales",
    foreignKeys = [
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("saleDate"), Index("supplierId")]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleDate: Long,
    val qalagiCount: Int = 0,
    val amount: Long,
    val paymentMethodId: Long,
    val supplierId: Long? = null,
    val isCredit: Boolean = false,
    val note: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 11) stock_counts — القات المتبقي آخر اليوم: خسارة فورية أو ترحيل
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "stock_counts", indices = [Index(value = ["countDate"], unique = true)])
data class StockCountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countDate: Long,
    val remainingQalagi: Int,
    val unitCost: Long,
    val remainingValue: Long,
    val disposition: StockDisposition = StockDisposition.LOSS,
    val carriedFromDate: Long? = null,
    val note: String? = null,
    val createdAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 12) expense_categories — مواصلات/أكل/إيجار/أخرى
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "expense_categories")
data class ExpenseCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String? = null,
    val sortOrder: Int = 0,
    val isActive: Boolean = true
)

// ────────────────────────────────────────────────────────────────
// 13) expenses — سجل مستقل عن فاتورة القات، لكنه يُخصم من ربح نفس اليوم
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("expenseDate"), Index("categoryId")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseDate: Long,
    val categoryId: Long,
    val amount: Long,
    val paymentMethodId: Long,
    val paidFromReserve: Boolean = false,
    val description: String? = null,
    val attachmentId: Long? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 14) debts — واجهتان: «لنا» (RECEIVABLE) و«علينا» (PAYABLE)
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("direction", "status"), Index("supplierId")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: DebtDirection,
    val counterpartyName: String,
    val supplierId: Long? = null,
    val amount: Long,
    val paidAmount: Long = 0,
    val dueDate: Long? = null,
    val status: DebtStatus = DebtStatus.OPEN,
    val origin: DebtOrigin = DebtOrigin.MANUAL,
    val originId: Long? = null,
    val note: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 15) debt_payments — سداد جزئي/كلي (كل سداد حركة محفظة أيضاً)
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("debtId")]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Long,
    val paidAt: Long,
    val paymentMethodId: Long,
    val attachmentId: Long? = null,
    val note: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 16) attachments — صور المستندات (مسار داخلي خاص بالتطبيق)
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "attachments", indices = [Index("ownerType", "ownerId")])
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: AttachOwner,
    val ownerId: Long? = null,
    val relativePath: String,
    val mime: String? = null,
    val sizeBytes: Long = 0,
    val createdAt: Long = 0
)
