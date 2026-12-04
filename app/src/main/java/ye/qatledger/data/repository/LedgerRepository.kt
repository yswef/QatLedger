package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.*
import ye.qatledger.domain.calc.SupplierRating
import ye.qatledger.domain.model.DebtDirection
import ye.qatledger.domain.model.DebtStatus
import ye.qatledger.domain.model.DrawStatus

/**
 * مستودع الدفاتر: يجمع الجداول في صفوف جاهزة للعرض (row models)
 * حتى تبقى الشاشات رقيقة ولا تكرر منطق الدمج.
 *
 * كل صف يحتوي الكيان الأصلي + الحقول المشتقة (اسم المورد، المتبقي، التقييم…).
 */

data class PurchaseRow(
    val purchase: PurchaseEntity,
    val supplierName: String,
    val due: Long
)

data class SupplierRow(
    val supplier: SupplierEntity,
    val due: Long,
    val purchasesTotal: Long,
    val qalagiTotal: Int,
    val invoiceCount: Int,
    val rating: Int,
    val lastPurchaseDate: Long?
)

data class DrawRow(
    val draw: DrawEntity,
    val partnerName: String,
    val methodName: String
)

data class DebtRow(
    val debt: DebtEntity,
    val remaining: Long
)

data class ExpenseRow(
    val expense: ExpenseEntity,
    val categoryName: String,
    val methodName: String
)

class LedgerRepository(private val db: QatDatabase) {

    // ── المشتريات ─────────────────────────────────────────────
    fun observePurchaseRows(): Flow<List<PurchaseRow>> = combine(
        db.purchaseDao().observeAll(),
        db.supplierDao().observeAll()
    ) { purchases, suppliers ->
        val names = suppliers.associate { it.id to it.name }
        purchases.map { p ->
            PurchaseRow(
                purchase = p,
                supplierName = names[p.supplierId] ?: "مورد محذوف",
                due = (p.totalAmount - p.paidAmount).coerceAtLeast(0)
            )
        }
    }

    fun observePurchase(id: Long): Flow<PurchaseRow?> = combine(
        db.purchaseDao().observeById(id),
        db.supplierDao().observeAll()
    ) { purchase, suppliers ->
        purchase?.let {
            PurchaseRow(
                purchase = it,
                supplierName = suppliers.firstOrNull { s -> s.id == it.supplierId }?.name ?: "مورد",
                due = (it.totalAmount - it.paidAmount).coerceAtLeast(0)
            )
        }
    }

    fun observePurchaseLines(purchaseId: Long): Flow<List<PurchaseLineEntity>> =
        db.purchaseLineDao().observeByPurchase(purchaseId)

    fun observePurchaseTotals(from: Long, to: Long): Flow<Pair<Long, Int>> =
        db.purchaseDao().observeRange(from, to).map { list ->
            list.sumOf { it.totalAmount } to list.sumOf { it.qalagiTotal }
        }

    // ── الرعويون + التقييم ────────────────────────────────────
    fun observeSupplierRows(): Flow<List<SupplierRow>> = combine(
        db.supplierDao().observeAll(),
        db.purchaseDao().observeAll(),
        db.debtDao().observeByDirection(DebtDirection.PAYABLE),
        db.saleDao().observeAll()
    ) { suppliers, purchases, payables, sales ->
        suppliers.map { s ->
            val own = purchases.filter { it.supplierId == s.id }
            val due = payables.filter { it.supplierId == s.id && it.status != DebtStatus.VOID }
                .sumOf { it.amount - it.paidAmount }
            val purchasedQalagi = own.sumOf { it.qalagiTotal }
            val soldFrom = sales.filter { it.supplierId == s.id }.sumOf { it.qalagiCount }
            SupplierRow(
                supplier = s,
                due = due,
                purchasesTotal = own.sumOf { it.totalAmount },
                qalagiTotal = purchasedQalagi,
                invoiceCount = own.size,
                rating = SupplierRating.stars(
                    purchasedQalagi = purchasedQalagi,
                    soldQalagi = soldFrom,
                    remainingAsLoss = 0,
                    activeDays = own.map { it.purchaseDate }.distinct().size,
                    manual = s.ratingManual
                ),
                lastPurchaseDate = own.maxOfOrNull { it.purchaseDate }
            )
        }
    }

    // ── السحوبات ──────────────────────────────────────────────
    fun observeDrawRows(): Flow<List<DrawRow>> = combine(
        db.drawDao().observeAll(),
        db.partnerDao().observeAll(),
        db.paymentDao().observeMethods()
    ) { draws, partners, methods ->
        val names = partners.associate { it.id to it.fullName }
        val shortNames = partners.associate { it.id to it.shortName }
        val methodNames = methods.associate { it.id to it.name }
        draws.map { d ->
            DrawRow(
                draw = d,
                partnerName = shortNames[d.partnerId] ?: names[d.partnerId] ?: "شريك",
                methodName = d.paymentMethodId?.let { methodNames[it] } ?: "—"
            )
        }
    }

    fun observePendingDraws(): Flow<List<DrawRow>> =
        observeDrawRows().map { rows -> rows.filter { it.draw.status == DrawStatus.PENDING_SIGNATURE } }

    fun observeDrawRow(id: Long): Flow<DrawRow?> =
        observeDrawRows().map { rows -> rows.firstOrNull { it.draw.id == id } }

    // ── المديونيات ────────────────────────────────────────────
    fun observeDebtRows(direction: DebtDirection): Flow<List<DebtRow>> =
        combine(
            db.debtDao().observeByDirection(direction),
            db.supplierDao().observeAll()
        ) { debts, suppliers ->
            val names = suppliers.associate { it.id to it.name }
            debts.map { d ->
                DebtRow(
                    debt = d,
                    remaining = (d.amount - d.paidAmount).coerceAtLeast(0)
                ).let { row ->
                    if (d.supplierId != null && row.debt.counterpartyName.isBlank()) {
                        row.copy(debt = d.copy(counterpartyName = names[d.supplierId] ?: d.counterpartyName))
                    } else row
                }
            }
        }

    // ── المصاريف ──────────────────────────────────────────────
    fun observeExpenseRows(date: Long): Flow<List<ExpenseRow>> = combine(
        db.expenseDao().observeByDate(date),
        db.expenseDao().observeCategories(),
        db.paymentDao().observeMethods()
    ) { expenses, categories, methods ->
        val catNames = categories.associate { it.id to it.name }
        val methodNames = methods.associate { it.id to it.name }
        expenses.map { e ->
            ExpenseRow(
                expense = e,
                categoryName = catNames[e.categoryId] ?: "مصروف",
                methodName = methodNames[e.paymentMethodId] ?: "—"
            )
        }
    }

    // ── المبيعات ──────────────────────────────────────────────
    fun observeSales(date: Long): Flow<List<SaleEntity>> = db.saleDao().observeByDate(date)

    fun observeSalesTotal(date: Long): Flow<Long> =
        combine(db.saleDao().observeByDate(date)) { list -> list.sumOf { it.amount } }

    // ── المرفقات ──────────────────────────────────────────────
    suspend fun attach(owner: ye.qatledger.domain.model.AttachOwner, ownerId: Long, path: String, mime: String?, size: Long): Long =
        db.attachmentDao().insert(
            AttachmentEntity(
                ownerType = owner, ownerId = ownerId, relativePath = path,
                mime = mime, sizeBytes = size, createdAt = System.currentTimeMillis()
            )
        )
}
