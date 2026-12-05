package ye.qatledger.data.local.seed

import androidx.room.withTransaction
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.*
import ye.qatledger.domain.model.*

/**
 * البيانات الأولية — تُزرع مرة واحدة عند أول تشغيل فقط.
 * الشركاء الثلاثة، المحاسب، طرق الدفع، المحافظ، تصنيفات المصاريف،
 * أسعار الصرف الافتراضية، والإعدادات الافتراضية.
 */
object SeedData {

    const val KEY_SEEDED = "seeded_v1"

    suspend fun seedIfNeeded(db: QatDatabase, now: Long, today: Long) {
        if (db.settingsDao().getValue(KEY_SEEDED) == "1") return

        db.withTransaction {
            // الشركاء الثلاثة + المحاسب
            val partners = listOf(
                PartnerEntity(
                    fullName = "يوسف عادل عبد الرحيم الحمزي", shortName = "يوسف",
                    role = PartnerRole.PARTNER, shareWeight = 1.0, phone = null,
                    avatarColor = "#0E7490", createdAt = now, updatedAt = now
                ),
                PartnerEntity(
                    fullName = "مروان", shortName = "مروان",
                    role = PartnerRole.PARTNER, shareWeight = 1.0,
                    avatarColor = "#7C3AED", createdAt = now, updatedAt = now
                ),
                PartnerEntity(
                    fullName = "محمد", shortName = "محمد",
                    role = PartnerRole.PARTNER, shareWeight = 1.0,
                    avatarColor = "#B45309", createdAt = now, updatedAt = now
                ),
                PartnerEntity(
                    fullName = "المحاسب", shortName = "المحاسب",
                    role = PartnerRole.ACCOUNTANT, shareWeight = 0.0,
                    avatarColor = "#2F7D5A", createdAt = now, updatedAt = now
                )
            )
            partners.forEach { db.partnerDao().insert(it) }

            // طرق الدفع
            val methods = listOf(
                PaymentMethodEntity(name = "نقد", kind = PaymentKind.CASH, icon = "payments", sortOrder = 0),
                PaymentMethodEntity(name = "جيب", kind = PaymentKind.JEED, icon = "wallet", sortOrder = 1),
                PaymentMethodEntity(name = "جوالي", kind = PaymentKind.JAWALI, icon = "phone", sortOrder = 2),
                PaymentMethodEntity(name = "ون كاش", kind = PaymentKind.ONE_CASH, icon = "account_balance_wallet", sortOrder = 3),
                PaymentMethodEntity(name = "كريمي", kind = PaymentKind.KURIMI, icon = "card", sortOrder = 4),
                PaymentMethodEntity(name = "أخرى", kind = PaymentKind.OTHER, icon = "more_horiz", sortOrder = 5)
            )
            val methodIds = methods.associate { it.kind to db.paymentDao().insertMethod(it) }

            // المحافظ: النقد منفصل عن المحافظ الإلكترونية
            db.paymentDao().insertWallet(
                WalletEntity(paymentMethodId = methodIds.getValue(PaymentKind.CASH), isCash = true, label = "الكاش")
            )
            listOf(PaymentKind.JEED, PaymentKind.JAWALI, PaymentKind.ONE_CASH, PaymentKind.KURIMI).forEach { kind ->
                db.paymentDao().insertWallet(
                    WalletEntity(paymentMethodId = methodIds.getValue(kind), isCash = false, label = null)
                )
            }

            // تصنيفات المصاريف
            listOf("مواصلات" to "directions_car", "أكل" to "restaurant", "إيجار" to "home", "أخرى" to "more_horiz")
                .forEachIndexed { i, (name, icon) ->
                    db.expenseDao().insertCategory(ExpenseCategoryEntity(name = name, icon = icon, sortOrder = i))
                }

            // أسعار الصرف الافتراضية
            db.exchangeRateDao().insert(
                ExchangeRateEntity(effectiveDate = today, sarToYer = 140, usdToYer = 530, createdAt = now, note = "القيمة الافتراضية")
            )

            // الإعدادات الافتراضية
            defaultSettings(today).forEach { (key, value) ->
                db.settingsDao().upsert(SettingsEntity(key = key, value = value, updatedAt = now))
            }
            db.settingsDao().upsert(SettingsEntity(key = KEY_SEEDED, value = "1", updatedAt = now))
        }
    }

    /** الإعدادات الافتراضية — تُستخدم أيضاً في إعادة التهيئة من النسخة الاحتياطية */
    fun defaultSettings(today: Long): Map<String, String> = mapOf(
        "theme_id" to "glass_light",
        "reserve_mode" to ReserveMode.FIXED.name,
        "reserve_target" to "20000",
        "reserve_balance" to "0",
        "reserve_variable_percent" to "10",
        "profit_period" to ProfitPeriod.DAILY.name,
        "sar_to_yer" to "140",
        "usd_to_yer" to "530",
        "company_name" to "شركة بيع القات — الشراكة الثلاثية",
        "city" to "صنعاء",
        "pin_enabled" to "false",
        "pin_hash" to "",
        "biometric_enabled" to "false",
        "reminder_enabled" to "false",
        "reminder_hour" to "20",
        "reminder_minute" to "0",
        "last_backup_at" to "0",
        "crisis_mode" to "false",
        "crisis_reason" to "",
        "crisis_since" to "0",
        "sales_input_mode" to "DAILY_TOTAL",
        "profit_basis" to "COGS",
        "distribution_vesting" to "PERIOD_END",
        "default_stock_disposition" to StockDisposition.LOSS.name,
        "schema_version" to "1",
        "created_at" to today.toString()
    )
}

