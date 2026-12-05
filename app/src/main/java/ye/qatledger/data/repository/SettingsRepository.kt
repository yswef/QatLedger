package ye.qatledger.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.SettingsEntity
import ye.qatledger.domain.model.*

/** مفاتيح الإعدادات — مكان واحد يمنع الأخطاء المطبعية */
object SettingsKeys {
    const val THEME = "theme_id"
    const val RESERVE_MODE = "reserve_mode"
    const val RESERVE_TARGET = "reserve_target"
    const val RESERVE_BALANCE = "reserve_balance"
    const val RESERVE_VARIABLE_PERCENT = "reserve_variable_percent"
    const val PROFIT_PERIOD = "profit_period"
    const val SAR_RATE = "sar_to_yer"
    const val USD_RATE = "usd_to_yer"
    const val COMPANY = "company_name"
    const val CITY = "city"
    const val PIN_ENABLED = "pin_enabled"
    const val PIN_HASH = "pin_hash"
    const val BIOMETRIC = "biometric_enabled"
    const val REMINDER = "reminder_enabled"
    const val REMINDER_HOUR = "reminder_hour"
    const val REMINDER_MINUTE = "reminder_minute"
    const val LAST_BACKUP = "last_backup_at"
    const val CRISIS_MODE = "crisis_mode"
    const val CRISIS_REASON = "crisis_reason"
    const val CRISIS_SINCE = "crisis_since"
    const val SALES_MODE = "sales_input_mode"
    const val PROFIT_BASIS = "profit_basis"
    const val VESTING = "distribution_vesting"
    const val STOCK_DISPOSITION = "default_stock_disposition"
}

/** حالة الإعدادات كما تقرأها الواجهة (مهيّأة بأنواع، لا نصوص) */
data class AppSettings(
    val themeId: String = "glass_light",
    val reserveMode: ReserveMode = ReserveMode.FIXED,
    val reserveTarget: Long = 20_000,
    val reserveBalance: Long = 0,
    val reservePercent: Int = 10,
    val profitPeriod: ProfitPeriod = ProfitPeriod.DAILY,
    val sarRate: Long = 140,
    val usdRate: Long = 530,
    val companyName: String = "شركة بيع القات — الشراكة الثلاثية",
    val city: String = "صنعاء",
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val lastBackupAt: Long = 0,
    val crisisMode: Boolean = false,
    val crisisReason: String = "",
    val defaultStockDisposition: StockDisposition = StockDisposition.LOSS
) {
    val reserveGap: Long get() = (reserveTarget - reserveBalance).coerceAtLeast(0)
}

/**
 * مستودع الإعدادات: كل شيء في جدول app_settings (مفتاح/قيمة) مع تحويل إلى نوع.
 * الثيم يُطبَّق فوراً لأن الواجهة تجمع هذا التدفق.
 */
class SettingsRepository(private val db: QatDatabase) {
    private val dao = db.settingsDao()

    val settings: Flow<AppSettings> = dao.observeAll().map { rows -> map(rows) }

    /** قراءة متزامنة (بلا Flow) — تُستخدم داخل معاملات الإقفال */
    suspend fun current(): AppSettings = map(dao.observeAll().first())

    private fun map(rows: List<SettingsEntity>): AppSettings {
        val m = rows.associate { it.key to it.value }
        fun s(key: String): String? = m[key]
        fun l(key: String, def: Long): Long = s(key)?.toLongOrNull() ?: def
        fun b(key: String, def: Boolean = false): Boolean = s(key)?.toBooleanStrictOrNull() ?: def
        return AppSettings(
            themeId = s(SettingsKeys.THEME) ?: "glass_light",
            reserveMode = s(SettingsKeys.RESERVE_MODE)?.let { runCatching { ReserveMode.valueOf(it) }.getOrNull() } ?: ReserveMode.FIXED,
            reserveTarget = l(SettingsKeys.RESERVE_TARGET, 20_000),
            reserveBalance = l(SettingsKeys.RESERVE_BALANCE, 0),
            reservePercent = l(SettingsKeys.RESERVE_VARIABLE_PERCENT, 10).toInt(),
            profitPeriod = s(SettingsKeys.PROFIT_PERIOD)?.let { runCatching { ProfitPeriod.valueOf(it) }.getOrNull() } ?: ProfitPeriod.DAILY,
            sarRate = l(SettingsKeys.SAR_RATE, 140).coerceAtLeast(1),
            usdRate = l(SettingsKeys.USD_RATE, 530).coerceAtLeast(1),
            companyName = s(SettingsKeys.COMPANY) ?: "شركة بيع القات — الشراكة الثلاثية",
            city = s(SettingsKeys.CITY) ?: "صنعاء",
            pinEnabled = b(SettingsKeys.PIN_ENABLED),
            biometricEnabled = b(SettingsKeys.BIOMETRIC),
            reminderEnabled = b(SettingsKeys.REMINDER),
            reminderHour = l(SettingsKeys.REMINDER_HOUR, 20).toInt(),
            reminderMinute = l(SettingsKeys.REMINDER_MINUTE, 0).toInt(),
            lastBackupAt = l(SettingsKeys.LAST_BACKUP, 0),
            crisisMode = b(SettingsKeys.CRISIS_MODE),
            crisisReason = s(SettingsKeys.CRISIS_REASON) ?: "",
            defaultStockDisposition = s(SettingsKeys.STOCK_DISPOSITION)
                ?.let { runCatching { StockDisposition.valueOf(it) }.getOrNull() } ?: StockDisposition.LOSS
        )
    }

    suspend fun get(key: String): String? = dao.getValue(key)

    suspend fun set(key: String, value: String, now: Long = System.currentTimeMillis()) {
        dao.upsert(SettingsEntity(key = key, value = value, updatedAt = now))
    }

    /** معرّفات الثيمات الثمانية — التحقق في طبقة البيانات دون معرفة الواجهة */
    val knownThemeIds: Set<String> = setOf(
        "neon_cyber", "aurora_glass", "glass_light", "minimal",
        "neumorphism", "warm_sunset", "luxury_gold", "modern_violet"
    )

    suspend fun setTheme(themeId: String) {
        require(themeId in knownThemeIds) { "ثيم غير معروف: $themeId" }
        set(SettingsKeys.THEME, themeId)
    }

    suspend fun setReserve(mode: ReserveMode, target: Long) {
        db.withTransaction {
            set(SettingsKeys.RESERVE_MODE, mode.name)
            set(SettingsKeys.RESERVE_TARGET, target.toString())
        }
    }

    suspend fun setProfitPeriod(period: ProfitPeriod) = set(SettingsKeys.PROFIT_PERIOD, period.name)

    suspend fun setRates(sar: Long, usd: Long) = db.withTransaction {
        set(SettingsKeys.SAR_RATE, sar.toString())
        set(SettingsKeys.USD_RATE, usd.toString())
        db.exchangeRateDao().insert(
            ye.qatledger.data.local.entity.ExchangeRateEntity(
                effectiveDate = ye.qatledger.core.time.DateUtils.today(),
                sarToYer = sar, usdToYer = usd, createdAt = System.currentTimeMillis(), note = "تحديث يدوي"
            )
        )
    }
}
