package ye.qatledger.data.local

import androidx.room.TypeConverter
import ye.qatledger.domain.model.*

/**
 * محوّلات Room.
 *
 * ملاحظة مهمة: Room 2.6 مع KSP يتطلب أن تطابق قابلية العدم (nullability) للأنواع
 * في المحوّل مع الحقل في الكيان. كل الحقول هنا غير قابلة للعدم، لذلك المحوّلات
 * غير قابلة للعدم في الاتجاهين — عدا استخراج القائمة النصية حيث تُقرأ أعمدة قديمة.
 * التخزين كنصوص (name) حتى تبقى القاعدة مقروءة ولا تنكسر لو أُعيد ترتيب enum.
 */
class Converters {

    // ── الشركاء ────────────────────────────────────────────────
    @TypeConverter fun partnerRoleToText(v: PartnerRole): String = v.name
    @TypeConverter fun textToPartnerRole(s: String): PartnerRole =
        runCatching { PartnerRole.valueOf(s) }.getOrDefault(PartnerRole.PARTNER)

    @TypeConverter fun partnerStatusToText(v: PartnerStatus): String = v.name
    @TypeConverter fun textToPartnerStatus(s: String): PartnerStatus =
        runCatching { PartnerStatus.valueOf(s) }.getOrDefault(PartnerStatus.ACTIVE)

    // ── الدفع والمحافظ ─────────────────────────────────────────
    @TypeConverter fun paymentKindToText(v: PaymentKind): String = v.name
    @TypeConverter fun textToPaymentKind(s: String): PaymentKind =
        runCatching { PaymentKind.valueOf(s) }.getOrDefault(PaymentKind.OTHER)

    @TypeConverter fun txnDirectionToText(v: TxnDirection): String = v.name
    @TypeConverter fun textToTxnDirection(s: String): TxnDirection =
        runCatching { TxnDirection.valueOf(s) }.getOrDefault(TxnDirection.IN)

    @TypeConverter fun txnRefTypeToText(v: TxnRefType): String = v.name
    @TypeConverter fun textToTxnRefType(s: String): TxnRefType =
        runCatching { TxnRefType.valueOf(s) }.getOrDefault(TxnRefType.MANUAL)

    // ── السحوبات ───────────────────────────────────────────────
    @TypeConverter fun drawTypeToText(v: DrawType): String = v.name
    @TypeConverter fun textToDrawType(s: String): DrawType =
        runCatching { DrawType.valueOf(s) }.getOrDefault(DrawType.CASH)

    @TypeConverter fun drawStatusToText(v: DrawStatus): String = v.name
    @TypeConverter fun textToDrawStatus(s: String): DrawStatus =
        runCatching { DrawStatus.valueOf(s) }.getOrDefault(DrawStatus.PENDING_SIGNATURE)

    // ── المديونيات ─────────────────────────────────────────────
    @TypeConverter fun debtDirectionToText(v: DebtDirection): String = v.name
    @TypeConverter fun textToDebtDirection(s: String): DebtDirection =
        runCatching { DebtDirection.valueOf(s) }.getOrDefault(DebtDirection.PAYABLE)

    @TypeConverter fun debtStatusToText(v: DebtStatus): String = v.name
    @TypeConverter fun textToDebtStatus(s: String): DebtStatus =
        runCatching { DebtStatus.valueOf(s) }.getOrDefault(DebtStatus.OPEN)

    @TypeConverter fun debtOriginToText(v: DebtOrigin): String = v.name
    @TypeConverter fun textToDebtOrigin(s: String): DebtOrigin =
        runCatching { DebtOrigin.valueOf(s) }.getOrDefault(DebtOrigin.MANUAL)

    // ── المخزون والحقوق ────────────────────────────────────────
    @TypeConverter fun stockDispositionToText(v: StockDisposition): String = v.name
    @TypeConverter fun textToStockDisposition(s: String): StockDisposition =
        runCatching { StockDisposition.valueOf(s) }.getOrDefault(StockDisposition.LOSS)

    @TypeConverter fun equityEntryTypeToText(v: EquityEntryType): String = v.name
    @TypeConverter fun textToEquityEntryType(s: String): EquityEntryType =
        runCatching { EquityEntryType.valueOf(s) }.getOrDefault(EquityEntryType.PROFIT_SHARE)

    @TypeConverter fun contributionSourceToText(v: ContributionSource): String = v.name
    @TypeConverter fun textToContributionSource(s: String): ContributionSource =
        runCatching { ContributionSource.valueOf(s) }.getOrDefault(ContributionSource.INITIAL)

    @TypeConverter fun profitPeriodToText(v: ProfitPeriod): String = v.name
    @TypeConverter fun textToProfitPeriod(s: String): ProfitPeriod =
        runCatching { ProfitPeriod.valueOf(s) }.getOrDefault(ProfitPeriod.DAILY)

    @TypeConverter fun reserveModeToText(v: ReserveMode): String = v.name
    @TypeConverter fun textToReserveMode(s: String): ReserveMode =
        runCatching { ReserveMode.valueOf(s) }.getOrDefault(ReserveMode.FIXED)

    // ── الموردون والتدقيق ──────────────────────────────────────
    @TypeConverter fun supplierTypeToText(v: SupplierType): String = v.name
    @TypeConverter fun textToSupplierType(s: String): SupplierType =
        runCatching { SupplierType.valueOf(s) }.getOrDefault(SupplierType.RAAWI)

    @TypeConverter fun auditActionToText(v: AuditAction): String = v.name
    @TypeConverter fun textToAuditAction(s: String): AuditAction =
        runCatching { AuditAction.valueOf(s) }.getOrDefault(AuditAction.UPDATE)

    @TypeConverter fun attachOwnerToText(v: AttachOwner): String = v.name
    @TypeConverter fun textToAttachOwner(s: String): AttachOwner =
        runCatching { AttachOwner.valueOf(s) }.getOrDefault(AttachOwner.NONE)

    @TypeConverter fun contractSignMethodToText(v: ContractSignMethod): String = v.name
    @TypeConverter fun textToContractSignMethod(s: String): ContractSignMethod =
        runCatching { ContractSignMethod.valueOf(s) }.getOrDefault(ContractSignMethod.CONFIRM)

    // ── القوائم النصية (أنواع القات، أرقام المحافظ) ────────────
    // تُخزَّن كنص مفصول بفاصل وحدة (0x1F) لتجنّب أي حاجة لمكتبة JSON
    @TypeConverter fun stringListToText(v: List<String>): String =
        v.filter { it.isNotBlank() }.joinToString("\u001F")

    @TypeConverter fun textToStringList(s: String?): List<String> =
        s?.takeIf { it.isNotBlank() }
            ?.split("\u001F")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    // ── منطقي ↔ 0/1 ───────────────────────────────────────────
    @TypeConverter fun booleanToInt(v: Boolean): Int = if (v) 1 else 0
    @TypeConverter fun intToBoolean(i: Int): Boolean = i != 0
}
