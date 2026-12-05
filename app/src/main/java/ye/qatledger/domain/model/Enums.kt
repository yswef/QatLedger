package ye.qatledger.domain.model

/**
 * كل حالات العمل في مكان واحد. تُخزَّن في Room كنصوص (name) عبر Converters
 * حتى تبقى القاعدة مقروءة ولا تنكسر لو أُعيد ترتيب الـ enum لاحقاً.
 */

enum class PartnerRole { PARTNER, ACCOUNTANT }

enum class PartnerStatus { ACTIVE, WITHDRAWN, PENALIZED }

enum class PaymentKind { CASH, JEED, JAWALI, ONE_CASH, KURIMI, OTHER }

enum class TxnDirection { IN, OUT }

enum class TxnRefType { SALE, EXPENSE, PURCHASE, DRAW, DEBT_PAYMENT, TRANSFER, MANUAL, CAPITAL }

enum class DrawType { CASH, WALLET_TRANSFER }

enum class DrawStatus { PENDING_SIGNATURE, APPROVED, VOID }

enum class DebtDirection { RECEIVABLE, PAYABLE }

enum class DebtStatus { OPEN, PARTIAL, SETTLED, VOID }

enum class StockDisposition { LOSS, CARRY }

enum class EquityEntryType {
    CAPITAL_IN, CAPITAL_DONATION, PROFIT_SHARE, LOSS_SHARE,
    DRAW, DRAW_VOID, DONATION, PENALTY, SETTLEMENT
}

enum class ProfitPeriod { DAILY, WEEKLY, SEMI_MONTHLY, MONTHLY }

enum class ReserveMode { FIXED, VARIABLE }

enum class SupplierType { RAAWI, MOWARRID }

enum class AuditAction { CREATE, UPDATE, VOID, DELETE, CLOSE_DAY, SIGN, IMPORT, EXPORT, CRISIS_TOGGLE, SETTINGS }

enum class AttachOwner { PURCHASE, DRAW, EXPENSE, DEBT, PENALTY, CONTRACT, NONE }

enum class ContributionSource { INITIAL, EXTRA, DONATION, SETTLEMENT }

enum class DebtOrigin { PURCHASE, SALE, MANUAL }

enum class ContractSignMethod { PIN, BIOMETRIC, CONFIRM }

/** أسماء عربية للعرض */
object Labels {
    val reserveMode = mapOf(
        ReserveMode.FIXED to "ثابت",
        ReserveMode.VARIABLE to "متغيّر"
    )
    val profitPeriod = mapOf(
        ProfitPeriod.DAILY to "يومي",
        ProfitPeriod.WEEKLY to "أسبوعي",
        ProfitPeriod.SEMI_MONTHLY to "نصف شهري",
        ProfitPeriod.MONTHLY to "شهري"
    )
    val drawStatus = mapOf(
        DrawStatus.PENDING_SIGNATURE to "بانتظار التوقيع",
        DrawStatus.APPROVED to "مُعتمد",
        DrawStatus.VOID to "ملغى"
    )
    val paymentKind = mapOf(
        PaymentKind.CASH to "نقد",
        PaymentKind.JEED to "جيب",
        PaymentKind.JAWALI to "جوالي",
        PaymentKind.ONE_CASH to "ون كاش",
        PaymentKind.KURIMI to "كريمي",
        PaymentKind.OTHER to "أخرى"
    )
    val equityType = mapOf(
        EquityEntryType.CAPITAL_IN to "رأس مال",
        EquityEntryType.CAPITAL_DONATION to "تبرع لرأس المال",
        EquityEntryType.PROFIT_SHARE to "نصيب ربح",
        EquityEntryType.LOSS_SHARE to "نصيب خسارة",
        EquityEntryType.DRAW to "سحب",
        EquityEntryType.DRAW_VOID to "إلغاء سحب",
        EquityEntryType.DONATION to "تبرع من الأرباح",
        EquityEntryType.PENALTY to "مصادرة (خيانة أمانة)",
        EquityEntryType.SETTLEMENT to "تسوية انسحاب"
    )
    val debtDirection = mapOf(
        DebtDirection.RECEIVABLE to "لنا",
        DebtDirection.PAYABLE to "علينا"
    )
    val supplierType = mapOf(
        SupplierType.RAAWI to "رعوي",
        SupplierType.MOWARRID to "مورد"
    )
}
