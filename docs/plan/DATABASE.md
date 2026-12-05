# نموذج قاعدة البيانات — QatLedger

> Room / SQLite محلية بالكامل. جميع المبالغ `INTEGER` بالريال اليمني (Long)، جميع التواريخ اليومية `INTEGER` = `epochDay` (UTC)، وجميع الأوقات `INTEGER` = epoch millis. لا أرقام عشرية عائمة في أي مبلغ.
> الملفات: `app/src/main/java/ye/qatledger/data/local/entity/*.kt` · `data/local/QatDatabase.kt` · `data/local/dao/*.kt`

---

## 0. اعتبارات عامة

- `id: Long` بمفتاح أساسي وتوليد تلقائي لكل الجداول، ما عدا `app_settings` (المفتاح نصي).
- كل الجداول «المالية» تحمل: `created_at`, `updated_at`, و`voided_at: Long?` (إلغاء بدل حذف بعد الإقفال — القرار A13).
- `DailyClosures.close_date` فريد (`UNIQUE`) — لا يمكن إقفال اليوم مرتين، والـ DAO يستخدم `@Insert(onConflict = ABORT)`.
- كل التعديلات تمر عبر مستودعات تُسجّل في `audit_log` (قبل/بعد JSON).
- علاقات `FOREIGN KEY` مع `onDelete = RESTRICT` للكيانات المالية، و`CASCADE` للمرفقات فقط.
- استعلامات الأرصدة تُحسب من `partner_equity_entries` (مصدر واحد للحقيقة) لا من أعمدة مخزنة، لتجنّب أي تضارب.

---

## 1. الإعدادات والثوابت

### `app_settings`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `key` | TEXT PK | `theme_id`, `reserve_mode`, `reserve_target`, `profit_period`, `sar_to_yer`, `usd_to_yer`, `pin_hash`, `pin_salt`, `biometric_enabled`, `reminder_enabled`, `reminder_time`, `last_backup_at`, `schema_version`, `company_name`, `city` |

القيم الافتراضية (Seed): `theme_id = glass_light` · `reserve_mode = FIXED` · `reserve_target = 20000` · `profit_period = DAILY` · `sar_to_yer = 140` · `usd_to_yer = 530` · `city = صنعاء`.

### `exchange_rates`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id` | INTEGER PK | |
| `effective_date` | INTEGER | اليوم |
| `sar_to_yer` | INTEGER | افتراضي 140 |
| `usd_to_yer` | INTEGER | افتراضي 530 |
| `note` | TEXT? | |

`UNIQUE(effective_date, currency)` غير لازم؛ نحتفظ بسجل واحد لكل يوم (`effective_date UNIQUE`) ويُستخدم «آخر سعر ≤ تاريخ التقرير» في التقارير التاريخية.

---

## 2. الشركاء والحقوق

### `partners`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id` | INTEGER PK | |
| `full_name` | TEXT | يوسف عادل عبد الرحيم الحمزي / مروان / محمد / المحاسب |
| `short_name` | TEXT | للعرض في الأزرار |
| `role` | TEXT | `PARTNER` أو `ACCOUNTANT` |
| `share_weight` | REAL | 1.0 لكل شريك ⇒ النسبة = 33.33% محسوبة |
| `phone`, `wallet_numbers` | TEXT? | `wallet_numbers` JSON (جيب/جوالي/…) |
| `joined_at` | INTEGER? | تاريخ الانضمام |
| `status` | TEXT | `ACTIVE` / `WITHDRAWN` / `PENALIZED` |
| `avatar_color` | TEXT? | لون الحرف الأول في الواجهة |

### `capital_contributions`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `partner_id`, `amount` | | |
| `source` | TEXT | `INITIAL` / `EXTRA` / `DONATION` / `SETTLEMENT` |
| `contributed_at` | INTEGER | |
| `note` | TEXT? | |
| `voided_at` | INTEGER? | |

### `profit_distributions` (لقطة توزيع — يومية أو فترة)
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `period_type` | | `DAILY` / `WEEKLY` / SEMI_MONTHLY / MONTHLY |
| `period_start`, `period_end` | INTEGER | |
| `gross_sales`, `cogs`, `expenses_total` | INTEGER | |
| `reserve_topup`, `net_profit`, `distributable` | INTEGER | |
| `per_partner_share`, `remainder` | INTEGER | القرار A5 |
| `closed_at` | INTEGER | |

### `partner_equity_entries` — **دفتر حقوق الملكية** (أهم جدول)
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `partner_id` | | |
| `entry_type` | TEXT | `CAPITAL_IN`, `CAPITAL_DONATION`, `PROFIT_SHARE`, `LOSS_SHARE`, `DRAW`, `DRAW_VOID`, `DONATION`, `PENALTY`, `SETTLEMENT` |
| `amount_signed` | INTEGER | موجب/سالب |
| `ref_type`, `ref_id` | TEXT?, INTEGER? | مثلاً `draw` / 12 |
| `entry_date` | INTEGER | |
| `note` | TEXT? | |
| `created_at` | INTEGER | |

### `draws`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `partner_id`, `amount` | | |
| `draw_type` | TEXT | `CASH` / `WALLET_TRANSFER` |
| `payment_method_id` | INTEGER? | للتحويل |
| `status` | TEXT | `PENDING_SIGNATURE` / `APPROVED` / `VOID` |
| `requested_at`, `approved_at`, `signed_at` | INTEGER? | |
| `signature_hash` | TEXT? | SHA-256 للتوقيع (A14) |
| `attachment_id` | INTEGER? | صورة مستند اختيارية |
| `note` | TEXT? | |
| `voided_at` | INTEGER? | |

### `contract_versions` / `contract_signatures`
`contract_versions`: `version_no`, `payload_json` (البنود المولّدة + بيانات الشركاء وقت التوليد), `hash`, `city='صنعاء'`, `generated_at`.
`contract_signatures`: `contract_version_id`, `partner_id`, `signed_at`, `method` (`PIN`/`BIOMETRIC`/`CONFIRM`), `hash` — `UNIQUE(contract_version_id, partner_id)`.

---

## 3. الموردون والمشتريات

### `suppliers`
| الحقل | النوع |
|---|---|
| `id`, `name`, `region` | |
| `phone` | TEXT? |
| `supplier_type` | TEXT (`RAAWI`/`MOWARRID`) |
| `qat_types` | TEXT (JSON: برع، قيفي، عنسي…) |
| `rating_manual` | INTEGER (1–5، اختياري) |
| `note` | TEXT? |
| `is_active` | INTEGER |

التقييم المحسوب (6.3 في الخطة) يُحسب في `domain/calc/SupplierRating.kt` من المبيعات/المشتريات/المتبقي، ولا يُخزَّن إلا `rating_manual`.

### `purchases` (فاتورة شراء القات)
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `invoice_no` | | `UNIQUE`، مولّد `YYYYMMDD-###` |
| `supplier_id` | INTEGER | `onDelete = RESTRICT` |
| `purchase_date` | INTEGER | |
| `qalagi_total` | INTEGER | مجموع البنود |
| `total_amount` | INTEGER | |
| `paid_amount` | INTEGER | |
| `due_amount` | INTEGER | = total − paid (يولّد دين «علينا» إن > 0) |
| `payment_method_id` | INTEGER? | |
| `note` | TEXT? | |
| `voided_at` | INTEGER? | |

### `purchase_lines`
`id`, `purchase_id`, `qat_type`, `qalagi_count`, `unit_price`, `line_total` (مخزّن للشفافية = count × price).
`UNIQUE(purchase_id, qat_type)` للسماح بنوع واحد لكل سطر بلا تكرار.

### `attachments`
`id`, `owner_type` (`PURCHASE`/`DRAW`/`EXPENSE`/`DEBT`/`PENALTY`), `owner_id`, `relative_path` (داخل `filesDir/attachments/…`), `mime`, `size_bytes`, `created_at`.
لا تُخزَّن الصور في القاعدة، ولا تُشارك تلقائياً (خارج نطاق النسخ الاحتياطي إلا بطلب).

---

## 4. البيع والقات المتبقي

### `sales`
| الحقل | النوع | ملاحظات |
|---|---|---|
| `id`, `sale_date`, `qalagi_count`, `amount` | | |
| `payment_method_id` | INTEGER | كاش/محفظة |
| `supplier_id` | INTEGER? | لنسبة البيع لرعوي معيّن (لتقييمه) |
| `is_credit` | INTEGER | إن كان آجلاً يولّد دين «لنا» |
| `voided_at` | INTEGER? | |

### `stock_counts`
`id`, `count_date UNIQUE`, `remaining_qalagi`, `unit_cost`, `remaining_value`, `disposition` (`LOSS` افتراضياً / `CARRY`), `carried_from_date` — يُستهلك في حساب COGS.

---

## 5. المصاريف والمحافظ والمديونيات

### `payment_methods` / `wallets` / `wallet_transactions`
`payment_methods`: `id`, `name`, `kind` (`CASH`/`JEED`/`JAWALI`/`ONE_CASH`/`KURIMI`/`OTHER`), `icon`, `sort_order`, `is_active`.
`wallets`: `id`, `payment_method_id UNIQUE`, `opening_balance`, `is_cash`.
`wallet_transactions`: `id`, `wallet_id`, `direction` (`IN`/`OUT`), `amount`, `txn_date`, `ref_type` (`SALE`/`EXPENSE`/`PURCHASE`/`DRAW`/`DEBT_PAYMENT`/`TRANSFER`/`MANUAL`), `ref_id`, `note`, `voided_at`.
المحفظة **لا تُعدَّل يدوياً**: رصيدها = `opening_balance + Σ transactions`.

### `expense_categories` / `expenses`
`expense_categories`: `id`, `name` (مواصلات/أكل/إيجار/أخرى), `icon`, `sort_order`.
`expenses`: `id`, `expense_date`, `category_id`, `amount`, `payment_method_id`, `paid_from_reserve` (0/1), `description`, `attachment_id`, `voided_at`.
سجل مستقل (قرار المستخدم) لكنه يدخل في معادلة ربح اليوم.

### `debts` / `debt_payments`
`debts`: `id`, `direction` (`RECEIVABLE`=لنا / `PAYABLE`=علينا), `counterparty_name`, `supplier_id?`, `amount`, `paid_amount`, `due_date?`, `status` (`OPEN`/`PARTIAL`/`SETTLED`/`VOID`), `origin_type` (`PURCHASE`/`SALE`/`MANUAL`), `origin_id`, `note`, `created_at`.
`debt_payments`: `id`, `debt_id`, `amount`, `paid_at`, `payment_method_id`, `attachment_id`, `voided_at`.

---

## 6. اليومية والتدقيق

### `daily_closures` (لقطة اليوم عند الإقفال — غير قابلة للتعديل)
`id`, `close_date UNIQUE`, `opening_cash`, `cash_sales_total`, `wallet_sales_total`, `credit_sales_total`, `purchases_total`, `expenses_total`, `remaining_qat_value`, `reserve_before`, `reserve_topup`, `reserve_after`, `gross_profit`, `net_profit`, `per_partner_share`, `remainder`, `distribution_id`, `report_snapshot` (نص التقرير المولّد), `is_locked` (1), `closed_at`.

### `audit_log`
`id`, `entity`, `entity_id`, `action` (`CREATE`/`UPDATE`/`VOID`/`DELETE`/`CLOSE_DAY`/`SIGN`/`IMPORT`/`EXPORT`/`CRISIS_TOGGLE`), `before_json`, `after_json`, `actor` (`ACCOUNTANT`), `created_at`.
لا يُحذف منه شيء أبداً، ويُظهر في شاشة «سجل التدقيق» مع فلترة.

### `backup_log`
`id`, `kind` (`EXPORT`/`IMPORT`), `file_name`, `checksum_sha256`, `schema_version`, `bytes`, `created_at`, `status`.

---

## 7. الفهارس (Indices)

```sql
CREATE INDEX idx_purchases_date      ON purchases(purchase_date);
CREATE INDEX idx_purchases_supplier  ON purchases(supplier_id);
CREATE INDEX idx_sales_date          ON sales(sale_date);
CREATE INDEX idx_expenses_date       ON expenses(expense_date);
CREATE INDEX idx_draws_partner       ON draws(partner_id, status);
CREATE INDEX idx_equity_partner_date ON partner_equity_entries(partner_id, entry_date);
CREATE INDEX idx_equity_ref          ON partner_equity_entries(ref_type, ref_id);
CREATE INDEX idx_debts_direction     ON debts(direction, status);
CREATE INDEX idx_audit_created       ON audit_log(created_at DESC);
CREATE INDEX idx_wallet_txn_wallet   ON wallet_transactions(wallet_id, txn_date);
CREATE INDEX idx_attachments_owner   ON attachments(owner_type, owner_id);
```

---

## 8. الأرصدة المشتقة (استعلامات جاهزة للـ DAO)

| الرصيد | المعادلة |
|---|---|
| كاش اليوم | Σ مبيعات كاش − Σ مصاريف مدفوعة كاش − Σ مشتريات مدفوعة نقداً − Σ سحوبات نقدية ± Σ مدفوعات/محصّلات ديون نقدية + رصيد افتتاحي |
| رصيد محفظة | `opening_balance + Σ wallet_transactions(direction=IN) − Σ (OUT)` |
| حقوق شريك | `SUM(partner_equity_entries.amount_signed) WHERE partner_id=?` |
| أرباح متراكمة | `SUM` حيث `entry_type IN (PROFIT_SHARE, LOSS_SHARE, DONATION, PENALTY)` |
| مسحوبات | `SUM(draws.amount) WHERE status != 'VOID'` |
| ديون لنا/علينا | `SUM(amount − paid_amount) WHERE direction=? AND status IN ('OPEN','PARTIAL')` |
| سيولة | `cash + Σ wallets` |

---

## 9. الهجرة والنسخ الاحتياطي

- `schema_version` في `app_settings` و`@Database(version = 1)` مبدئياً. أي تغيير لاحق يمرّ بـ `Migration` صريحة (لا `fallbackToDestructiveMigration` أبداً — بيانات مالية).
- نسخة احتياطية = ZIP يحتوي: `qatledger.db` (بعد `VACUUM INTO`)، `settings.json`، `attachments/` اختيارياً، `manifest.json` (schema_version، checksum لكل ملف، تاريخ، عدد السجلات).
- الاستيراد: تحقق من manifest + checksum → نسخة أمان تلقائية للحالة الحالية → استبدال ذري (rename) → إعادة فتح القاعدة → تسجيل في `audit_log` و`backup_log`. أي فشل = تراجع.

---

## 10. محتوى Seed الأولي

| الجدول | البيانات |
|---|---|
| `partners` | يوسف عادل عبد الرحيم الحمزي (PARTNER) · مروان (PARTNER) · محمد (PARTNER) · المحاسب (ACCOUNTANT) — الأوزان 1.0 |
| `payment_methods` | نقد (CASH) · جيب (JEED) · جوالي (JAWALI) · ون كاش (ONE_CASH) · كريمي (KURIMI) · أخرى (OTHER) |
| `wallets` | جيب · جوالي · ون كاش · كريمي (أرصدة افتتاحية 0) + محفظة النقد |
| `expense_categories` | مواصلات · أكل · إيجار · أخرى |
| `exchange_rates` | اليوم: SAR 140، USD 530 |
| `app_settings` | الثيم، الاحتياطي، فترة التوزيع، المدينة «صنعاء»، اسم الشركة |

> رأس المال الأولي **لا** يُزرع تلقائياً: يُدخله المحاسب من شاشة «رأس المال» ليبقى القيد موثّقاً في سجل التدقيق.
