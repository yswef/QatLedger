package ye.qatledger.data.local.seed

import androidx.room.withTransaction
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.*
import ye.qatledger.domain.model.*

/**
 * بيانات تجريبية (اختيارية) لتجربة التطبيق قبل الاستخدام الحقيقي.
 * تُزرع فقط عندما يطلب المحاسب ذلك من الإعدادات، وكل سطر يحمل وسم «بيانات تجريبية»
 * حتى يسهل التمييز والحذف لاحقاً.
 *
 * ⚠️ تجريبية بحتة: لا تُستخدم أساساً لأي حساب فعلي، والتطبيق يعمل بلا بيانات تجريبية.
 */
object DemoData {

    const val NOTE = "بيانات تجريبية"

    suspend fun seed(db: QatDatabase, now: Long = System.currentTimeMillis()) {
        val today = DateUtils.today()
        db.withTransaction {
            val partners = db.partnerDao().observeAllSnapshot().filter { it.role == PartnerRole.PARTNER }
            if (partners.isEmpty()) return@withTransaction
            val cash = db.paymentDao().observeMethodsSnapshot().firstOrNull { it.kind == PaymentKind.CASH }
                ?: return@withTransaction

            // رأس مال افتتاحي 100,000 ر.ي لكل شريك
            partners.forEach { p ->
                db.capitalDao().insert(
                    CapitalContributionEntity(
                        partnerId = p.id, amount = 100_000, source = ContributionSource.INITIAL,
                        contributedAt = today - 20, note = "$NOTE — رأس مال افتتاحي", createdAt = now
                    )
                )
                db.equityDao().insert(
                    EquityEntryEntity(
                        partnerId = p.id, entryType = EquityEntryType.CAPITAL_IN, amountSigned = 100_000,
                        refType = "capital", refId = null, entryDate = today - 20, note = NOTE, createdAt = now
                    )
                )
            }

            // موردان
            val supplierA = db.supplierDao().insert(
                SupplierEntity(name = "أبو علي الحيمي", phone = "777000111", qatTypes = listOf("برع"), createdAt = now, updatedAt = now)
            )
            val supplierB = db.supplierDao().insert(
                SupplierEntity(name = "صالح الرعوي", phone = "733222333", qatTypes = listOf("سائل"), createdAt = now, updatedAt = now)
            )

            // ستة أيام: شراء + بيع + مصروف
            (5 downTo 0).forEach { offset ->
                val day = today - offset
                val qalagi = 40 + offset * 3
                val unitPrice = 1_200L
                val total = qalagi * unitPrice
                val purchaseId = db.purchaseDao().insert(
                    PurchaseEntity(
                        invoiceNo = "DEMO-$day", supplierId = supplierA, purchaseDate = day,
                        qalagiTotal = qalagi, totalAmount = total, paidAmount = total, dueAmount = 0,
                        paymentMethodId = cash.id, note = NOTE, createdAt = now, updatedAt = now
                    )
                )
                db.purchaseLineDao().insert(
                    PurchaseLineEntity(
                        purchaseId = purchaseId, qatType = if (offset % 2 == 0) "برع" else "سائل",
                        qalagi = qalagi, unitPrice = unitPrice, lineTotal = total, createdAt = now
                    )
                )
                val sales = total + (14_000L - offset * 1_200L)
                db.saleDao().insert(
                    SaleEntity(
                        saleDate = day, qalagiCount = qalagi - offset * 2, amount = sales,
                        paymentMethodId = cash.id, note = NOTE, createdAt = now
                    )
                )
                db.expenseDao().insert(
                    ExpenseEntity(
                        expenseDate = day, categoryId = null, amount = 3_000L + offset * 200,
                        paymentMethodId = cash.id, description = "$NOTE — مواصلات وأكل", createdAt = now
                    )
                )
            }

            // دين لنا + دين علينا
            db.debtDao().insert(
                DebtEntity(
                    direction = DebtDirection.RECEIVABLE, counterpartyName = "أبو محمد (زبون)",
                    amount = 25_000, paidAmount = 0, dueDate = today + 4,
                    origin = DebtOrigin.MANUAL, note = "$NOTE — باقي حساب", createdAt = now, updatedAt = now
                )
            )
            db.debtDao().insert(
                DebtEntity(
                    direction = DebtDirection.PAYABLE, counterpartyName = "صالح الرعوي", supplierId = supplierB,
                    amount = 40_000, paidAmount = 10_000, dueDate = today + 8,
                    origin = DebtOrigin.PURCHASE, note = "$NOTE — باقي فاتورة قات", createdAt = now, updatedAt = now
                )
            )

            // سحب واحد بانتظار التوقيع
            val first = partners.first()
            val drawId = db.drawDao().insert(
                DrawEntity(
                    partnerId = first.id, amount = 8_000, drawType = DrawType.CASH,
                    paymentMethodId = cash.id, status = DrawStatus.PENDING_SIGNATURE,
                    requestedAt = now, note = "$NOTE — سحب مصروف شخصي", createdAt = now
                )
            )
            db.equityDao().insert(
                EquityEntryEntity(
                    partnerId = first.id, entryType = EquityEntryType.DRAW, amountSigned = -8_000,
                    refType = "draw", refId = drawId, entryDate = today, note = NOTE, createdAt = now
                )
            )
        }
    }
}
