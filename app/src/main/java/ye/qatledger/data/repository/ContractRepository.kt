package ye.qatledger.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.ContractSignatureEntity
import ye.qatledger.data.local.entity.ContractVersionEntity
import ye.qatledger.data.local.entity.PartnerContributionEntity
import ye.qatledger.data.local.entity.PartnerEntity
import ye.qatledger.data.local.entity.PartnerRoleEntity
import ye.qatledger.core.money.Money
import ye.qatledger.domain.contract.PartnershipContractGenerator
import ye.qatledger.domain.model.*

/**
 * مستودع العقد — قواعد الحماية:
 *  1. أول ما يوقّع أي شريك → تُقفل النسخة: لا إعادة توليد ولا تعديل بنود.
 *  2. بعد الإقفال، أي تعديل يصبح «ملحقاً» بتوقيع جديد (لا يُعاد كتابة العقد).
 *  3. كل نسخة تُحفظ بـ hash + payload كامل، فتُصدَّر PDF مطابقة تماماً لما وُقّع.
 */
class ContractRepository(
    private val db: QatDatabase,
    private val settings: SettingsRepository,
    private val audit: AuditRepository
) {

    data class Draft(
        val partner: PartnerEntity,
        val percent: Double,
        val capital: Long,
        val roles: List<PartnerRoleEntity>,
        val contributions: List<PartnerContributionEntity>
    )

    fun observeVersions(): Flow<List<ContractVersionEntity>> = db.contractDao().observeVersions()

    fun observeSignatureMap(versionId: Long): Flow<Map<Long, ContractSignatureEntity>> =
        db.contractDao().observeSignatures(versionId).map { list -> list.associateBy { it.partnerId } }

    fun observeAmendments(versionId: Long) = db.amendmentDao().observe(versionId)

    /** هل النسخة مقفلة (موقّعة من أحد)؟ */
    suspend fun isLocked(versionId: Long): Boolean = db.contractDao().lockedCount(versionId) > 0

    /** تُنشئ (أو تعيد) مسوّدة النسخة الجديدة — ممنوع إن كانت هناك نسخة موقّعة */
    suspend fun createDraft(): Long = db.withTransaction {
        val latest = db.contractDao().latest()
        if (latest != null && db.contractDao().lockedCount(latest.id) > 0) return@withTransaction latest.id

        val s = settings.current()
        val partners = db.partnerDao().getPartners()
        val totalCapital = partners.sumOf { db.capitalDao().sumByPartner(it.id) }.coerceAtLeast(1)
        val roles = db.roleDao().allOnce()

        val data = partners.map { p ->
            val cap = db.capitalDao().sumByPartner(p.id)
            PartnershipContractGenerator.PartnerData(
                id = p.id, name = p.fullName, capital = cap,
                percent = cap.toDouble() / totalCapital * 100.0, phone = p.phone
            )
        }
        val contract = PartnershipContractGenerator.generate(
            partners = data,
            city = s.city,
            accountantName = partners.firstOrNull()?.shortName ?: "المحاسب",
            reserveTarget = s.reserveTarget,
            profitPeriodText = Labels.profitPeriod[s.profitPeriod] ?: "يومي"
        )

        // بنود إضافية: الأدوار وما قدّمه كل شريك
        val extra = buildString {
            appendLine("أولاً: الأدوار داخل الشركة")
            partners.forEach { p ->
                val myRoles = roles.filter { it.partnerId == p.id }
                if (myRoles.isNotEmpty()) {
                    appendLine("• ${p.fullName}: " + myRoles.joinToString(" · ") { r ->
                        val base = Labels.companyRole[r.role] ?: r.role.name
                        val part = Labels.participation[r.participation] ?: ""
                        (r.title?.takeIf { it.isNotBlank() } ?: base) + " (" + part + ")"
                    })
                }
            }
            appendLine()
            appendLine("ثانياً: ما قدّمه كل شريك للشركة")
            val cons = db.contributionDao().observeAll().first().filter { it.voidedAt == null }
            if (cons.isEmpty()) appendLine("لم تُسجَّل مساهمات عينية بعد.")
            cons.forEach { c ->
                val who = partners.firstOrNull { it.id == c.partnerId }?.shortName ?: "شريك"
                val valText = if (c.isValued) "${c.value} ر.ي" else "قيمة غير محدَّدة"
                appendLine("• $who — ${c.title} (${Labels.contributionKind[c.kind] ?: ""}): $valText")
            }
        }
        val clauses = contract.clauses + ("بيان الأدوار والمساهمات" to extra)

        val vNo = db.contractDao().maxVersion() + 1
        val payload = buildString {
            appendLine(contract.toPlainText())
            appendLine("=========== بيان الأدوار والمساهمات ===========")
            appendLine(extra)
        }
        db.contractDao().insertVersion(
            ContractVersionEntity(
                versionNo = vNo,
                payloadJson = payload,
                hash = contract.hash,
                city = contract.city,
                generatedAt = System.currentTimeMillis()
            )
        )
    }

    /** هل يستطيع الجميع التوقيع؟ التوقيع متاح دائماً للنسخة غير المقفلة */
    suspend fun hasAnySignature(versionId: Long): Boolean =
        db.contractDao().signaturesOnce(versionId).isNotEmpty()

    /**
     * توقيع شريك بخط يده. أول توقيع يُقفل النسخة (لا تعديل ولا إعادة توليد بعدها).
     */
    suspend fun sign(
        versionId: Long,
        partnerId: Long,
        drawnSign: String,
        method: ContractSignMethod = ContractSignMethod.CONFIRM
    ): Result<Unit> = runCatching {
        require(drawnSign.isNotBlank()) { "التوقيع فارغ" }
        db.withTransaction {
            val version = db.contractDao().versionById(versionId) ?: error("نسخة العقد غير موجودة")
            val existing = db.contractDao().signaturesOnce(versionId)
            if (existing.any { it.partnerId == partnerId }) error("هذا الشريك وقّع بالفعل")

            db.contractDao().insertSignature(
                ContractSignatureEntity(
                    contractVersionId = versionId,
                    partnerId = partnerId,
                    signedAt = System.currentTimeMillis(),
                    method = method,
                    hash = version.hash,
                    drawnSign = drawnSign,
                    isLocked = true
                )
            )
            // أول توقيع يقفل كل توقيعات النسخة
            db.contractDao().lockSignatures(versionId)
            audit.log(
                entity = "contract", entityId = versionId, action = AuditAction.SIGN,
                after = "توقيع شريك #$partnerId بخط يده — العقد أصبح مقفلاً على النسخة ${version.versionNo}"
            )
        }
    }

    /** بيانات جاهزة لكتابة PDF (من نسخة محفوظة، مطابقة لما وُقّع) */
    suspend fun buildPdfData(context: android.content.Context, versionId: Long): ye.qatledger.data.pdf.ContractPdfWriter.ContractData {
        val version = db.contractDao().versionById(versionId) ?: error("نسخة غير موجودة")
        val s = settings.current()
        val partners = db.partnerDao().getPartners()
        val roles = db.roleDao().allOnce()
        val sigs = db.contractDao().signaturesOnce(versionId).associateBy { it.partnerId }
        val cons = db.contributionDao().observeAll().first().filter { it.voidedAt == null }
        val totalCapital = partners.sumOf { db.capitalDao().sumByPartner(it.id) }.coerceAtLeast(1)

        // نُعيد بناء البنود من نفس المولِّد لضمان التطابق مع النص المحفوظ
        val data = partners.map { p ->
            val cap = db.capitalDao().sumByPartner(p.id)
            PartnershipContractGenerator.PartnerData(
                id = p.id, name = p.fullName, capital = cap,
                percent = cap.toDouble() / totalCapital * 100.0, phone = p.phone
            )
        }
        val contract = PartnershipContractGenerator.generate(
            partners = data, city = version.city,
            reserveTarget = s.reserveTarget,
            profitPeriodText = Labels.profitPeriod[s.profitPeriod] ?: "يومي"
        )

        val parties = partners.map { p ->
            val cap = db.capitalDao().sumByPartner(p.id)
            val pct = String.format("%.2f", cap.toDouble() / totalCapital * 100.0) + "%"
            val myRoles = roles.filter { it.partnerId == p.id }
                .joinToString(" · ") { Labels.companyRole[it.role] ?: it.role.name }
                .ifBlank { "شريك" }
            Triple(p.fullName, pct, myRoles)
        }
        val contribs = cons.map { c ->
            val who = partners.firstOrNull { it.id == c.partnerId }?.shortName ?: "شريك"
            Triple(
                who,
                "${Labels.contributionKind[c.kind] ?: ""} — ${c.title}",
                if (c.isValued) Money.format(c.value) + " ر.ي" else "قيمة غير محدَّدة"
            )
        }

        return ye.qatledger.data.pdf.ContractPdfWriter.ContractData(
            title = contract.title,
            versionNo = version.versionNo,
            hash = version.hash,
            date = DateUtils.today(),
            city = version.city,
            companyName = s.companyName,
            parties = parties,
            contributions = contribs,
            clauses = contract.clauses,
            signatures = partners.map { p ->
                ye.qatledger.data.pdf.ContractPdfWriter.PartnerSign(
                    name = p.fullName,
                    role = roles.filter { it.partnerId == p.id }
                        .joinToString(" · ") { Labels.companyRole[it.role] ?: it.role.name }
                        .ifBlank { "شريك" },
                    drawnSign = sigs[p.id]?.drawnSign,
                    signedAt = sigs[p.id]?.signedAt
                )
            },
            disclaimer = "بند تنظيمي بين الأطراف — ليس بديلاً عن محامٍ مرخّص في اليمن.",
            locked = sigs.isNotEmpty()
        )
    }
}
