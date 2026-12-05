package ye.qatledger.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ye.qatledger.domain.model.*

/**
 * الكيانات المضافة في المرحلة 9:
 *  26) الأسواق (لكل يوم سوقه، وتُبنى منه الإحصاءات)
 *  27) مساهمات الشركاء العينية (تطبيق، أصول، معدات، جهد…)
 *  28) أدوار الشركاء في الشركة (سطر لكل دور)
 *  29) تعديلات العقد الموقّعة (يُقفل العقد بعد أول توقيع)
 */

// ────────────────────────────────────────────────────────────────
// 26) markets — السوق الذي عملنا فيه (يُختار عند الإقفال أو بداية اليوم)
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "markets", indices = [Index(value = ["name"], unique = true)])
data class MarketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val region: String? = null,
    val note: String? = null,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 27) partner_contributions — ما قدّمه كل شريك للشركة (عيناً أو خدمة)
//     application = تطبيق الهاتف · asset = أصل (أرض/معدة/سيارة) · cash-in-kind …
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "partner_contributions",
    foreignKeys = [
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"], childColumns = ["partnerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("partnerId"), Index("contributionDate")]
)
data class PartnerContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerId: Long,
    val kind: ContributionKind = ContributionKind.OTHER,
    val title: String,
    /** القيمة بالريال — 0 يعني «غير محدَّدة القيمة» ويُعرض كذلك بصراحة */
    val value: Long = 0,
    val isValued: Boolean = false,
    val description: String? = null,
    /** هل يزيد هذا الأصل رصيد الشريك في دفتر الحقوق؟ */
    val countsTowardCapital: Boolean = false,
    val contributionDate: Long,
    val note: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)

// ────────────────────────────────────────────────────────────────
// 28) partner_roles — أدوار كل شخص داخل الشركة (مشارك بالمال / بالجهد فقط)
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "partner_roles",
    foreignKeys = [
        ForeignKey(
            entity = PartnerEntity::class,
            parentColumns = ["id"], childColumns = ["partnerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("partnerId")]
)
data class PartnerRoleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerId: Long,
    val role: CompanyRole,
    val title: String? = null,
    val description: String? = null,
    /** مشارك بالمال أم بالجهد فقط أم الاثنان */
    val participation: ParticipationBasis = ParticipationBasis.CAPITAL,
    /** نسبة من الأرباح إن كانت مختلفة عن التوزيع المتساوي (0 = متساوٍ) */
    val profitSharePercent: Int = 0,
    val createdAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 29) contract_amendments — تعديلات تُوقَّع بخط اليد وتُلحق بنفس النسخة
//     (العقد الموقّع لا يُعاد توليده؛ التعديل يُضاف كملحق موقّع برسم)
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "contract_amendments",
    foreignKeys = [
        ForeignKey(
            entity = ContractVersionEntity::class,
            parentColumns = ["id"], childColumns = ["contractVersionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("contractVersionId")]
)
data class ContractAmendmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractVersionId: Long,
    val body: String,
    val createdByPartnerId: Long? = null,
    val createdAt: Long = 0,
    val signaturesJson: String = ""
)
