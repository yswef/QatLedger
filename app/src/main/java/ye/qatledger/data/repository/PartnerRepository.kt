package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.DrawEntity
import ye.qatledger.data.local.entity.EquityEntryEntity
import ye.qatledger.data.local.entity.PartnerEntity
import ye.qatledger.domain.model.DrawStatus
import ye.qatledger.domain.model.PartnerRole

/** صف جاهز للعرض في شاشة الشركاء */
data class PartnerCard(
    val partner: PartnerEntity,
    val balance: Long,
    val capital: Long,
    val profit: Long,
    val drawn: Long,
    val pendingDraws: Long
) {
    val available: Long get() = balance - pendingDraws
}

/**
 * مستودع الشركاء: يدمج ملفات الشركاء مع دفتر الحقوق والسحوبات.
 * لا يخزّن أرصدة، بل يحسبها من الدفتر (مصدر واحد للحقيقة).
 */
class PartnerRepository(private val db: QatDatabase) {

    fun observePartners(): Flow<List<PartnerEntity>> = db.partnerDao().observePartners()

    fun observeAllPeople(): Flow<List<PartnerEntity>> = db.partnerDao().observeAll()

    fun observeCards(): Flow<List<PartnerCard>> =
        combine(
            db.partnerDao().observeAll(),
            db.equityDao().observeBalances(),
            db.capitalDao().observeAll(),
            db.drawDao().observeAll()
        ) { people, balances, capital, draws ->
            val balanceMap = balances.associate { it.partnerId to it.total }
            val partners = people.filter { it.role == PartnerRole.PARTNER }
            partners.map { p ->
                val pDraws = draws.filter { it.partnerId == p.id }
                val pending = pDraws.filter { it.status == DrawStatus.PENDING_SIGNATURE }.sumOf { it.amount }
                val drawn = pDraws.filter { it.status != DrawStatus.VOID }.sumOf { it.amount }
                val capitalSum = capital.filter { it.partnerId == p.id }.sumOf { it.amount }
                val balance = balanceMap[p.id] ?: 0
                PartnerCard(
                    partner = p,
                    balance = balance,
                    capital = capitalSum.takeIf { it > 0 } ?: profitPartOf(balance, drawn),
                    profit = balance - drawn,
                    drawn = drawn,
                    pendingDraws = pending
                )
            }
        }

    /** احتياط: عندما لا توجد قيود رأس مال صريحة بعد، نعرض الرصيد كما هو */
    private fun profitPartOf(balance: Long, drawn: Long): Long = (balance - drawn).coerceAtLeast(0)

    fun observePartner(id: Long): Flow<PartnerEntity?> = db.partnerDao().observeById(id)

    fun observeEquity(id: Long): Flow<List<EquityEntryEntity>> = db.equityDao().observeByPartner(id)

    fun observeDraws(id: Long): Flow<List<DrawEntity>> = db.drawDao().observeByPartner(id)

    fun observeCapital(id: Long): Flow<List<ye.qatledger.data.local.entity.CapitalContributionEntity>> =
        db.capitalDao().observeByPartner(id)

    fun observeTotalCapital(): Flow<Long> = db.capitalDao().observeTotalCapital()

    fun observeBalance(id: Long): Flow<Long> = db.equityDao().observeBalance(id)

    fun observeCrisis(): Flow<String> = db.settingsDao().observeValue(SettingsKeys.CRISIS_MODE).map { it ?: "false" }
}
