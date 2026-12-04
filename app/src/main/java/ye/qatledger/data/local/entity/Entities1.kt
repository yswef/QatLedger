package ye.qatledger.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ye.qatledger.domain.model.*

/**
 * الكيانات الأساسية (1/3): الإعدادات، الحفظ المفتاحي، الشركاء، أسعار الصرف، طرق الدفع، المحافظ.
 */

// ────────────────────────────────────────────────────────────────
// 1) app_settings — إعدادات مفتاح/قيمة (الثيم، الاحتياط، التواريخ…)
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "app_settings")
data class SettingsEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = 0L
)

// ────────────────────────────────────────────────────────────────
// 2) partners — الشركاء الثلاثة + المحاسب
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "partners",
    indices = [Index("role"), Index("status")]
)
data class PartnerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val shortName: String,
    val role: PartnerRole,
    val shareWeight: Double = 1.0,
    val phone: String? = null,
    val walletNumbers: List<String> = emptyList(),
    val joinedAt: Long? = null,
    val status: PartnerStatus = PartnerStatus.ACTIVE,
    val avatarColor: String? = null,
    val isWithdrawn: Boolean = false,
    val withdrawnAt: Long? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 3) exchange_rates — سعر الصرف بتاريخه (1 ر.س = 140 · 1$ = 530)
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "exchange_rates", indices = [Index(value = ["effectiveDate"], unique = true)])
data class ExchangeRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val effectiveDate: Long,
    val sarToYer: Long,
    val usdToYer: Long,
    val note: String? = null,
    val createdAt: Long = 0
)

// ────────────────────────────────────────────────────────────────
// 4) payment_methods — نقد/جيب/جوالي/ون كاش/كريمي/أخرى
// ────────────────────────────────────────────────────────────────
@Entity(tableName = "payment_methods", indices = [Index(value = ["kind"])])
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: PaymentKind,
    val icon: String? = null,
    val sortOrder: Int = 0,
    val isActive: Boolean = true
)

// ────────────────────────────────────────────────────────────────
// 5) wallets — المحافظ الإلكترونية منفصلة عن الكاش
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "wallets",
    foreignKeys = [
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["paymentMethodId"], unique = true)]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentMethodId: Long,
    val openingBalance: Long = 0,
    val isCash: Boolean = false,
    val label: String? = null
)

// ────────────────────────────────────────────────────────────────
// 6) wallet_transactions — الدفتر الذي يجعل رصيد المحفظة قابلاً للتحقق
// ────────────────────────────────────────────────────────────────
@Entity(
    tableName = "wallet_transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("walletId", "txnDate"), Index("refType", "refId")]
)
data class WalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val walletId: Long,
    val direction: TxnDirection,
    val amount: Long,
    val txnDate: Long,
    val refType: TxnRefType,
    val refId: Long? = null,
    val note: String? = null,
    val createdAt: Long = 0,
    val voidedAt: Long? = null
)
