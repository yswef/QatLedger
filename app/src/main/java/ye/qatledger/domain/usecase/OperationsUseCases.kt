package ye.qatledger.domain.usecase

import androidx.room.withTransaction
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.*
import ye.qatledger.data.repository.SettingsRepository
import ye.qatledger.domain.model.*

/**
 * حالات الاستخدام اليومية (Domain layer):
 * كل عملية مالية = كتابة في السجل الصحيح + حركة محفظة مقابلة إن كان هناك نقد/محفظة.
 * لا يوجد أي حساب مالي داخل الواجهة؛ الواجهة تستدعي هذه الدوال فقط.
 *
 * المرحلة 0: شراء/بيع/مصروف/سحب/توقيع/تبرع (تُكتب الآن)
 * المرحلة 1: إقفال اليوم والتوزيع (يُضاف في ملف CloseDayUseCase.kt)
 */
class OperationsUseCases(
    private val db: QatDatabase,
    private val settings: SettingsRepository
) {

    // ────────────────────────────────────────────────────────────
    // 1) شراء قات: فاتورة + بنود + دفع جزئي + دين «علينا» تلقائي
    // ────────────────────────────────────────────────────────────
    suspend fun recordPurchase(
        supplierId: Long,
        purchaseDate: Long = DateUtils.today(),
        lines: List<PurchaseLineInput>,
        paidAmount: Long,
        paymentMethodId: Long?,
        note: String? = null
    ): Long = db.withTransaction {
        require(lines.isNotEmpty()) { "الفاتورة تحتاج بنداً واحداً على الأقل" }
        require(lines.all { it.qalagiCount > 0 && it.unitPrice > 0 }) { "عدد وسعر العلاقية يجب أن يكونا أكبر من صفر" }

        val qalagiTotal = lines.sumOf { it.qalagiCount }
        val total = lines.sumOf { it.qalagiCount.toLong() * it.unitPrice }
        val paid = paidAmount.coerceIn(0, total)
        val due = total - paid

        val invoiceNo = nextInvoiceNo(purchaseDate)
        val purchaseId = db.purchaseDao().insert(
            PurchaseEntity(
                invoiceNo = invoiceNo,
                supplierId = supplierId,
                purchaseDate = purchaseDate,
                qalagiTotal = qalagiTotal,
                totalAmount = total,
                paidAmount = paid,
                dueAmount = due,
                paymentMethodId = paymentMethodId,
                note = note,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )

        db.purchaseLineDao().insertAll(
            lines.map {
                PurchaseLineEntity(
                    purchaseId = purchaseId,
                    qatType = it.qatType.ifBlank { "قات" },
                    qalagiCount = it.qalagiCount,
                    unitPrice = it.unitPrice,
                    lineTotal = it.qalagiCount.toLong() * it.unitPrice
                )
            }
        )

        // الخروج النقدي من المحفظة
        if (paid > 0 && paymentMethodId != null) {
            val wallet = db.paymentDao().wallets().firstOrNull { it.paymentMethodId == paymentMethodId }
            if (wallet != null) {
                db.paymentDao().insertTransaction(
                    WalletTransactionEntity(
                        walletId = wallet.id, direction = TxnDirection.OUT, amount = paid,
                        txnDate = purchaseDate, refType = TxnRefType.PURCHASE, refId = purchaseId,
                        note = "فاتورة شراء $invoiceNo", createdAt = System.currentTimeMillis()
                    )
                )
            }
        }

        // المتبقي يصبح ديناً «علينا» للمورد
        if (due > 0) {
            val supplier = db.supplierDao().getById(supplierId)
            db.debtDao().insert(
                DebtEntity(
                    direction = DebtDirection.PAYABLE,
                    counterpartyName = supplier?.name ?: "مورد",
                    supplierId = supplierId,
                    amount = due,
                    dueDate = null,
                    status = DebtStatus.OPEN,
                    origin = DebtOrigin.PURCHASE,
                    originId = purchaseId,
                    note = "باقي فاتورة $invoiceNo",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        purchaseId
    }

    private suspend fun nextInvoiceNo(date: Long): String {
        val d = DateUtils.toDate(date)
        val prefix = "%04d%02d%02d".format(d.year, d.monthValue, d.dayOfMonth)
        val count = db.purchaseDao().countByInvoicePrefix(prefix) + 1
        return "$prefix-${"%03d".format(count)}"
    }

    // ────────────────────────────────────────────────────────────
    // 2) بيع (إجمالي اليوم أو عملية منفردة) + إيداع في المحفظة
    // ────────────────────────────────────────────────────────────
    suspend fun recordSale(
        saleDate: Long = DateUtils.today(),
        amount: Long,
        paymentMethodId: Long,
        qalagiCount: Int = 0,
        supplierId: Long? = null,
        isCredit: Boolean = false,
        note: String? = null
    ): Long = db.withTransaction {
        require(amount > 0) { "مبلغ البيع يجب أن يكون أكبر من صفر" }
        val id = db.saleDao().insert(
            SaleEntity(
                saleDate = saleDate, qalagiCount = qalagiCount, amount = amount,
                paymentMethodId = paymentMethodId, supplierId = supplierId,
                isCredit = isCredit, note = note, createdAt = System.currentTimeMillis()
            )
        )
        if (!isCredit) {
            val wallet = db.paymentDao().wallets().firstOrNull { it.paymentMethodId == paymentMethodId }
            if (wallet != null) {
                db.paymentDao().insertTransaction(
                    WalletTransactionEntity(
                        walletId = wallet.id, direction = TxnDirection.IN, amount = amount,
                        txnDate = saleDate, refType = TxnRefType.SALE, refId = id,
                        note = note, createdAt = System.currentTimeMillis()
                    )
                )
            }
        } else {
            db.debtDao().insert(
                DebtEntity(
                    direction = DebtDirection.RECEIVABLE, counterpartyName = "مشتري آجل",
                    amount = amount, status = DebtStatus.OPEN, origin = DebtOrigin.SALE, originId = id,
                    note = note, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
                )
            )
        }
        id
    }

    // ────────────────────────────────────────────────────────────
    // 3) مصروف تشغيلي (سجل مستقل، يُخصم من ربح نفس اليوم)
    // ────────────────────────────────────────────────────────────
    suspend fun recordExpense(
        categoryId: Long,
        amount: Long,
        paymentMethodId: Long,
        expenseDate: Long = DateUtils.today(),
        description: String? = null,
        paidFromReserve: Boolean = false
    ): Long = db.withTransaction {
        require(amount > 0) { "مبلغ المصروف يجب أن يكون أكبر من صفر" }
        val id = db.expenseDao().insert(
            ExpenseEntity(
                expenseDate = expenseDate, categoryId = categoryId, amount = amount,
                paymentMethodId = paymentMethodId, description = description,
                paidFromReserve = paidFromReserve, createdAt = System.currentTimeMillis()
            )
        )
        val wallet = db.paymentDao().wallets().firstOrNull { it.paymentMethodId == paymentMethodId }
        if (wallet != null) {
            db.paymentDao().insertTransaction(
                WalletTransactionEntity(
                    walletId = wallet.id, direction = TxnDirection.OUT, amount = amount,
                    txnDate = expenseDate, refType = TxnRefType.EXPENSE, refId = id,
                    note = description, createdAt = System.currentTimeMillis()
                )
            )
        }
        // خصم من الاحتياط يحصل في الإقفال؛ هنا نكتفي بالوسم paidFromReserve
        id
    }

    // ────────────────────────────────────────────────────────────
    // 4) سحب شريك: يُسجَّل فوراً «بانتظار التوقيع» ويُخصم من المتاح
    // ────────────────────────────────────────────────────────────
    suspend fun recordDraw(
        partnerId: Long,
        amount: Long,
        paymentMethodId: Long,
        drawType: DrawType = DrawType.CASH,
        note: String? = null,
        attachmentId: Long? = null,
        date: Long = DateUtils.today()
    ): Long = db.withTransaction {
        require(amount > 0) { "مبلغ السحب يجب أن يكون أكبر من صفر" }
        val now = System.currentTimeMillis()
        val id = db.drawDao().insert(
            DrawEntity(
                partnerId = partnerId, amount = amount, drawType = drawType,
                paymentMethodId = paymentMethodId, status = DrawStatus.PENDING_SIGNATURE,
                requestedAt = now, attachmentId = attachmentId, note = note,
                createdAt = now
            )
        )
        // قيد سالب في دفتر حقوق الشريك
        db.equityDao().insert(
            EquityEntryEntity(
                partnerId = partnerId, entryType = EquityEntryType.DRAW, amountSigned = -amount,
                refType = "draw", refId = id, entryDate = date,
                note = note, createdAt = now
            )
        )
        // خروج النقد من المحفظة
        db.paymentDao().wallets().firstOrNull { it.paymentMethodId == paymentMethodId }?.let { wallet ->
            db.paymentDao().insertTransaction(
                WalletTransactionEntity(
                    walletId = wallet.id, direction = TxnDirection.OUT, amount = amount,
                    txnDate = date, refType = TxnRefType.DRAW, refId = id,
                    note = "سحب شريك #$id", createdAt = System.currentTimeMillis()
                )
            )
        }
        id
    }

    /** توقيع الشريك على السحب → «مُعتمد» */
    suspend fun signDraw(drawId: Long, method: ContractSignMethod, signatureHash: String): Boolean =
        db.withTransaction {
            val draw = db.drawDao().getById(drawId) ?: return@withTransaction false
            if (draw.status != DrawStatus.PENDING_SIGNATURE) return@withTransaction false
            db.drawDao().update(
                draw.copy(
                    status = DrawStatus.APPROVED,
                    approvedAt = System.currentTimeMillis(),
                    signedAt = System.currentTimeMillis(),
                    signatureHash = signatureHash
                )
            )
            true
        }

    /** إلغاء سحب (قبل أو بعد التوقيع، بقرار المحاسب) → يعيد الرصيد */
    suspend fun voidDraw(drawId: Long): Boolean = db.withTransaction {
        val draw = db.drawDao().getById(drawId) ?: return@withTransaction false
        if (draw.status == DrawStatus.VOID) return@withTransaction false
        val now = System.currentTimeMillis()
        db.drawDao().markVoided(drawId, now)
        db.equityDao().insert(
            EquityEntryEntity(
                partnerId = draw.partnerId, entryType = EquityEntryType.DRAW_VOID, amountSigned = draw.amount,
                refType = "draw", refId = drawId, entryDate = DateUtils.today(),
                note = "إلغاء سحب", createdAt = now
            )
        )
        db.paymentDao().voidByRef(TxnRefType.DRAW, drawId, now)
        true
    }

    // ────────────────────────────────────────────────────────────
    // 5) تبرع شريك من أرباحه لرأس المال (قرار فردي)
    // ────────────────────────────────────────────────────────────
    suspend fun donateToCapital(partnerId: Long, amount: Long, note: String? = null): Boolean =
        db.withTransaction {
            if (amount <= 0) return@withTransaction false
            // التحقق من كفاية الرصيد يتم في الواجهة/المحسّن، والقيد يُسجَّل دائمًا في سجل التدقيق
            val now = System.currentTimeMillis()
            val today = DateUtils.today()
            db.equityDao().insert(
                EquityEntryEntity(
                    partnerId = partnerId, entryType = EquityEntryType.DONATION, amountSigned = -amount,
                    refType = "donation", refId = null, entryDate = today,
                    note = note ?: "تبرع لرأس المال", createdAt = now
                )
            )
            db.equityDao().insert(
                EquityEntryEntity(
                    partnerId = partnerId, entryType = EquityEntryType.CAPITAL_DONATION, amountSigned = amount,
                    refType = "donation", refId = null, entryDate = today,
                    note = note ?: "تبرع لرأس المال", createdAt = now
                )
            )
            db.capitalDao().insert(
                CapitalContributionEntity(
                    partnerId = partnerId, amount = amount, source = ContributionSource.DONATION,
                    contributedAt = today, note = note, createdAt = now
                )
            )
            true
        }

    // ────────────────────────────────────────────────────────────
    // 6) رأس مال أولي/إضافي
    // ────────────────────────────────────────────────────────────
    suspend fun addCapital(partnerId: Long, amount: Long, source: ContributionSource, note: String? = null): Boolean =
        db.withTransaction {
            if (amount <= 0) return@withTransaction false
            val now = System.currentTimeMillis()
            val today = DateUtils.today()
            db.capitalDao().insert(
                CapitalContributionEntity(
                    partnerId = partnerId, amount = amount, source = source,
                    contributedAt = today, note = note, createdAt = now
                )
            )
            db.equityDao().insert(
                EquityEntryEntity(
                    partnerId = partnerId, entryType = EquityEntryType.CAPITAL_IN, amountSigned = amount,
                    refType = "capital", refId = null, entryDate = today,
                    note = note ?: "رأس مال", createdAt = now
                )
            )
            true
        }

    // ────────────────────────────────────────────────────────────
    // 7) تسديد دين (لنا أو علينا) + حركة محفظة
    // ────────────────────────────────────────────────────────────
    suspend fun payDebt(debtId: Long, amount: Long, paymentMethodId: Long, date: Long = DateUtils.today()): Boolean =
        db.withTransaction {
            val debt = db.debtDao().getById(debtId) ?: return@withTransaction false
            if (amount <= 0) return@withTransaction false
            val remaining = debt.amount - debt.paidAmount
            val applied = amount.coerceAtMost(remaining)
            if (applied <= 0) return@withTransaction false

            val now = System.currentTimeMillis()
            db.debtPaymentDao().insert(
                DebtPaymentEntity(
                    debtId = debtId, amount = applied, paidAt = date,
                    paymentMethodId = paymentMethodId, createdAt = now
                )
            )
            val newPaid = debt.paidAmount + applied
            db.debtDao().update(
                debt.copy(
                    paidAmount = newPaid,
                    status = if (newPaid >= debt.amount) DebtStatus.SETTLED else DebtStatus.PARTIAL,
                    updatedAt = now
                )
            )
            db.paymentDao().wallets().firstOrNull { it.paymentMethodId == paymentMethodId }?.let { wallet ->
                val direction = if (debt.direction == DebtDirection.PAYABLE) TxnDirection.OUT else TxnDirection.IN
                db.paymentDao().insertTransaction(
                    WalletTransactionEntity(
                        walletId = wallet.id, direction = direction, amount = applied,
                        txnDate = date, refType = TxnRefType.DEBT_PAYMENT, refId = debtId,
                        note = "سداد ${debt.counterpartyName}", createdAt = now
                    )
                )
            }
            true
        }
}

data class PurchaseLineInput(val qatType: String, val qalagiCount: Int, val unitPrice: Long)
