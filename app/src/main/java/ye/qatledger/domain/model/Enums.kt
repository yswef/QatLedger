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

enum class AttachOwner { PURCHASE, DRAW, EXPENSE, DEBT, PENALTY, CONTRACT, CONTRIBUTION, NONE }

/** نوع ما قدّمه الشريك للشركة */
enum class ContributionKind {
    APPLICATION,   // تطبيق/برنامج
    ASSET,         // أصل مادي (أرض، سيارة، معدات)
    EQUIPMENT,     // معدة/جهاز
    VEHICLE,       // وسيلة نقل
    EFFORT,        // جهد/عمل
    RELATIONS,     // علاقات/تسهيلات/ضمانات
    CASH_IN_KIND,  // عينية بضاعة
    DOCUMENTATION, // أوراق/تراخيص/تسجيل
    OTHER
}

/** أساس المشاركة: بالمال، بالجهد، أو كلاهما */
enum class ParticipationBasis { CAPITAL, EFFORT, BOTH }

/** أدوار داخل الشركة */
enum class CompanyRole {
    OWNER_PARTNER,     // شريك مالك
    OPERATIONS,        // مشغّل/ميداني
    PURCHASING,        // مسؤول الشراء من الرعويين
    SALES,             // مسؤول البيع
    ACCOUNTING,        // المحاسبة والمستخدم الوحيد للتطبيق
    TECHNOLOGY,        // التقنية/التطبيق والأجهزة
    LOGISTICS,         // نقل ومواصلات
    SECURITY,          // حماية/ضمان
    SUPERVISION,       // إشراف ومتابعة
    OTHER
}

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
    val contributionKind = mapOf(
        ContributionKind.APPLICATION to "تطبيق/برنامج",
        ContributionKind.ASSET to "أصل مادي",
        ContributionKind.EQUIPMENT to "معدة/جهاز",
        ContributionKind.VEHICLE to "وسيلة نقل",
        ContributionKind.EFFORT to "جهد وعمل",
        ContributionKind.RELATIONS to "علاقات وتسهيلات",
        ContributionKind.CASH_IN_KIND to "بضاعة عينية",
        ContributionKind.DOCUMENTATION to "أوراق وتراخيص",
        ContributionKind.OTHER to "أخرى"
    )
    val participation = mapOf(
        ParticipationBasis.CAPITAL to "بالمال",
        ParticipationBasis.EFFORT to "بالجهد فقط",
        ParticipationBasis.BOTH to "بالمال والجهد"
    )
    val companyRole = mapOf(
        CompanyRole.OWNER_PARTNER to "شريك مالك",
        CompanyRole.OPERATIONS to "تشغيل ميداني",
        CompanyRole.PURCHASING to "مسؤول الشراء",
        CompanyRole.SALES to "مسؤول البيع",
        CompanyRole.ACCOUNTING to "المحاسبة والدفتر",
        CompanyRole.TECHNOLOGY to "التقنية والتطبيق",
        CompanyRole.LOGISTICS to "النقل والمواصلات",
        CompanyRole.SECURITY to "الحماية والضمان",
        CompanyRole.SUPERVISION to "الإشراف والمتابعة",
        CompanyRole.OTHER to "أخرى"
    )
    val weekdays = mapOf(
        1 to "الاثنين", 2 to "الثلاثاء", 3 to "الأربعاء", 4 to "الخميس",
        5 to "الجمعة", 6 to "السبت", 7 to "الأحد"
    )
}
