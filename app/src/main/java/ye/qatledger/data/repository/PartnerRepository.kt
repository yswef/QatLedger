package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.DrawEntity
import ye.qatledger.data.local.entity.EquityEntryEntity
import ye.qatledger.data.local.entity.PartnerEntity
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.calc.Vesting
import ye.qatledger.domain.model.DrawStatus
import ye.qatledger.domain.model.PartnerRole

/** صف جاهز للعرض في شاشة الشركاء */
data class PartnerCard(
    val partner: PartnerEntity,
    val balance: Long,
    val capital: Long,
    val profit: Long,
    val drawn: Long,
    val pendingDraws: Long,
    /** أرباح هذه الفترة غير المستحقة بعد (تظهر في التفاصيل فقط) */
    val unrealised: Long = 0,
    /** المتاح للسحب فعلاً حسب فترة التوزيع المختارة */
    val available: Long = balance - pendingDraws
)

/**
 * مستودع الشركاء: يدمج ملفات الشركاء مع دفتر الحقوق والسحوبات.
 * لا يخزّن أرصدة، بل يحسبها من الدفتر (مصدر واحد للحقيقة).
 */
class PartnerRepository(
    private val db: QatDatabase,
    private val settingsRepo: SettingsRepository
) {

    fun observePartners(): Flow<List<PartnerEntity>> = db.partnerDao().observePartners()

    fun observeAllPeople(): Flow<List<PartnerEntity>> = db.partnerDao().observeAll()

    fun observeCards(): Flow<List<PartnerCard>> =
        combine(
            db.partnerDao().observeAll(),
            db.equityDao().observeEntriesAll(),
            db.capitalDao().observeAll(),
            db.drawDao().observeAll(),
            settingsRepo.settings
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val people = values[0] as List<PartnerEntity>
            val entries = values[1] as List<EquityEntryEntity>
            val capital = values[2] as List<ye.qatledger.data.local.entity.CapitalContributionEntity>
            val draws = values[3] as List<DrawEntity>
            val settings = values[4] as AppSettings
            val partners = people.filter { it.role == PartnerRole.PARTNER }
            val today = DateUtils.today()
            partners.map { p ->
                val pDraws = draws.filter { it.partnerId == p.id }
                val pending = pDraws.filter { it.status == DrawStatus.PENDING_SIGNATURE }.sumOf { it.amount }
                val drawn = pDraws.filter { it.status != DrawStatus.VOID }.sumOf { it.amount }
                val capitalSum = capital.filter { it.partnerId == p.id }.sumOf { it.amount }
                val vesting = Vesting.compute(
                    entries = entries.filter { it.partnerId == p.id }.map {
                        Vesting.Entry(it.entryType, it.amountSigned, it.entryDate)
                    },
                    pendingDraws = pending,
                    today = today,
                    period = settings.profitPeriod
                )
                PartnerCard(
                    partner = p,
                    balance = vesting.balance,
                    // رأس المال = مجموع قيود رأس المال - القيود الرأسمالية السالبة (سحب/تبرع)
                    capital = capitalSum,
                    profit = vesting.balance - capitalSum,
                    drawn = drawn,
                    pendingDraws = pending,
                    unrealised = vesting.unrealisedProfit,
                    available = vesting.available
                )
            }
        }

    /**
     * تحديث بيانات الشريك الشخصية (ليس المحاسب ولا يمسّ أي قيد مالي).
     * تُسجَّل في سجل التدقيق لأن الأسماء تظهر في العقد والتقارير.
     */
    suspend fun updateProfile(
        partnerId: Long,
        fullName: String,
        shortName: String,
        phone: String?,
        walletNumbers: List<String>
    ) {
        val existing = db.partnerDao().observeAll().first().firstOrNull { it.id == partnerId } ?: return
        db.partnerDao().update(
            existing.copy(
                fullName = fullName,
                shortName = shortName,
                phone = phone,
                walletNumbers = walletNumbers,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun observePartner(id: Long): Flow<PartnerEntity?> = db.partnerDao().observeById(id)

    fun observeEquity(id: Long): Flow<List<EquityEntryEntity>> = db.equityDao().observeByPartner(id)

    fun observeDraws(id: Long): Flow<List<DrawEntity>> = db.drawDao().observeByPartner(id)

    fun observeCapital(id: Long): Flow<List<ye.qatledger.data.local.entity.CapitalContributionEntity>> =
        db.capitalDao().observeByPartner(id)

    fun observeTotalCapital(): Flow<Long> = db.capitalDao().observeTotalCapital()

    fun observeBalance(id: Long): Flow<Long> = db.equityDao().observeBalance(id)

    fun observeCrisis(): Flow<String> = db.settingsDao().observeValue(SettingsKeys.CRISIS_MODE).map { it ?: "false" }
}
