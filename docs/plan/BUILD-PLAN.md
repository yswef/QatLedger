# خطة بناء تطبيق «دفتر القات» — QatLedger

> **حالة المستودع الآن: التطبيق مكتمل عبر 6 مراحل، وكل مرحلة موسومة (tag) ومبنية بنجاح في CI.**
> هذه الخطة هي المرجع التصميمي: **خطة الملفات + نموذج قاعدة البيانات + القرارات المعتمدة**.

---

## 1. ملخص تنفيذي

| البند | القيمة |
|---|---|
| الاسم الظاهر | دفتر القات — QatLedger |
| المنصة | Android أصلي، Kotlin + Jetpack Compose (Material 3) |
| قاعدة البيانات | Room / SQLite محلية فقط، **بدون أي صلاحية إنترنت في المانيفست** |
| العملة الأساسية | الريال اليمني (أعداد صحيحة `Long`)، وعرض ثانوي بالريال السعودي والدولار |
| الدخول | مستخدم واحد (المحاسب) + قفل PIN/بصمة اختياري |
| النشر | GitHub Actions → APK موقّع → GitHub Release، حذف الإصدارات السابقة |
| الطبقات | `data` (Room + مستودعات) / `domain` (حسابات وقواعد العمل) / `ui` (Compose + ViewModels) |
| عدد الملفات المتوقع | ~70 ملف Kotlin، ~9–11 ألف سطر، 25 جدولاً، ~30 شاشة/مسار |
| اللغة | عربية RTL بالكامل، أرقام لاتينية بفواصل آلاف (`12,933`) |

**مبدأ حاكم:** لا منطق مالي داخل الواجهة. كل حساب (ربح، احتياط، توزيع، خسارة، رصيد شريك، تقييم رعوي) يعيش في `domain/calc` كدوال نقية قابلة للاختبار (JVM unit tests). الواجهة تعرض فقط.

---

## 2. قرارات تصميمية مقترحة (تحتاج موافقتك — مرقّمة لسهولة الرد)

| # | القرار | الاقتراح |
|---|---|---|
| A1 | أساس حساب الربح اليومي | **تكلفة البضاعة المباعة** (استحقاقي): `الربح = المبيعات − (المشتريات − قيمة القات المتبقي المرحّل) − المصاريف التشغيلية`. لا يُحسب من فرق الكاش حتى لا يختلط بالسحوبات والمديونيات. |
| A2 | القات المتبقي | قيمته = عدد العلاقي المتبقي × متوسط تكلفة العلاقية في مشتريات اليوم. **افتراضي: خسارة** (يدخل تلقائياً في التكلفة). **بديل: ترحيل** (يبقى أصلاً/مخزوناً ولا يُخصم اليوم). |
| A3 | الاحتياطي | هدف واحد `reserve_target`. نمط **ثابت**: نفس المبلغ كل يوم. نمط **متغيّر**: نسبة من متوسط ربح آخر 7 أيام أو مبلغ يدخله المحاسب. عند الإقفال: يُكمَّل النقص من ربح اليوم فقط (`topup = min(target − current, max(profit,0))`)، ولا يُسحب من الاحتياط لتعويض خسارة. |
| A4 | فترة التوزيع | الربح يُقيَّد في حساب كل شريك **يومياً** عند الإقفال (حتى تبقى الأرصدة صحيحة)، لكن يصبح **قابلاً للسحب** عند نهاية الفترة المختارة (يومي/أسبوعي/نصف شهري/شهري). الإعداد يحدد «نافذة الاستحقاق» لا لحظة القيد. |
| A5 | تقسيم غير قابل للقسمة | `perPartner = distributable / 3`، والباقي (0–2 ريال) يُضاف للأول بالترتيب حسب معرّف الشريك، ويُسجَّل صراحةً كـ `remainder` في تقرير الإقفال (لا أرقام ضائعة). |
| A6 | الخسارة | تُقسَّم بالتساوي أيضاً: تُخصم من الأرباح المتراكمة للشريك، فإن لم تكفِ تُخصم من رأس ماله (وتظهر في كشفه كـ `LOSS_SHARE`). |
| A7 | السحب | يُسجَّل فوراً بحالة `PENDING_SIGNATURE`، ويُخصم من «الرصيد المتاح» مباشرة. عند توقيع الشريك → `APPROVED`. يمكن للمحاسب إلغاؤه → `VOID` (يُعاد الرصيد، ويُسجَّل في التدقيق). |
| A8 | التبرع لرأس المال | قرار فردي: ينقل مبلغاً من «أرباح الشريك» إلى «رأس مال الشركة» مع بقاء ملكيته للشريك (يزيد رأسماله هو). لا يحتاج موافقة. |
| A9 | بند الانسحاب | حاسبة تسوية: استحقاق = 50% من رأسمال الشريك، يُدفع فقط إذا (أ) `crisisMode = false` و(ب) السيولة (كاش + محافظ) تغطي الالتزامات. `crisisMode` يفعّله المحاسب وحده مع سبب وتاريخ، ويُسجَّل في التدقيق. |
| A10 | خيانة الأمانة | زر محمي بتأكيد مزدوج + سبب + مرفق: يصادر **الأرباح المتراكمة** للشريك ويوزّعها بالتساوي على الباقين، ويُسجَّل كل شيء في التدقيق. لا يمس رأس المال (يبقى للمحاسبة السليمة) إلا بقرار يدوي منفصل. |
| A11 | المديونيات | الشراء الآجل يولّد ديناً «علينا» للمورد تلقائياً. البيع الآجل (اختياري) يولّد ديناً «لنا». السداد يولّد حركة محفظة + أثر في الكاش. |
| A12 | المحافظ | أرصدة مستقلة (جيب/جوالي/ون كاش/كريمي) مدعومة بـ **دفتر حركات** (`wallet_transactions`) وليس بتعديل رقم يدوي. الكاش أيضاً محفظة من نوع `CASH` لكن يظهر في قسم منفصل في الواجهة. |
| A13 | الحذف | لا حذف فيزيائي لأي عملية مالية بعد إقفال اليوم: تُستخدم `voided_at` (إلغاء) + سجل تدقيق. الحذف الفيزيائي مسموح فقط قبل الإقفال ومع تأكيد. |
| A14 | التوقيع الإلكتروني | لكل شريك توقيع داخل التطبيق (اضغط للتوقيع + تأكيد PIN)، مع بصمة تشفير `SHA-256` تربط (المعرّف، المبلغ، الوقت، التوقيع السابق) — بند في العقد يجعله ملزماً بالتراضي. |
| A15 | التقرير اليومي «التلقائي» | بدون إنترنت لا يوجد إرسال حقيقي في الخلفية: عند الإقفال يُولَّد التقرير ويُخزَّن، ويُفتح **ورقة المشاركة** مباشرة (واتساب/أي تطبيق) بضغطة واحدة، مع إشعار تذكيري في حال لم يُشارَك. |
| A16 | الإصدار | `versionCode` = رقم تشغيل الـ CI، `versionName` = `1.0.<n>`، ووسم `v1.0.<n>`. مفتاح التوقيع ثابت وoutsourced إلى GitHub Secrets لضمان التحديث السلس. |
| A17 | حقن التبعيات | حاوية يدوية `AppContainer` (بدون Hilt) لتقليل نقاط فشل البناء ووقت الترجمة، مع تعليقات توضيحية. إن أردت Hilt أضيفها لاحقاً. |
| A18 | التصدير | TXT/Markdown + CSV للمشاركة، و PDF عبر `android.graphics.pdf` (يدعم العربية والتشكيل) في مرحلة لاحقة. |

---

## 3. المعمارية والتدفق

```
┌──────────────────────────── ui ────────────────────────────┐
│ Compose Screens  ←  ViewModel (StateFlow<UiState>)          │
│ QatTheme (8 ثيمات) · NavigationShell (5 أنماط تنقل)         │
└───────────────▲──────────────────────────────┬──────────────┘
                │ UiState / Events             │ usecases
┌───────────────┴────────────── domain ────────▼──────────────┐
│ usecase: CloseDay, RecordPurchase, RecordDraw, SplitProfit  │
│ calc:    ProfitCalculator, ReserveTopUp, Distributor,       │
│          SupplierRating, PartnerStatement, ExitSettlement   │
│ contract: PartnershipContractGenerator                      │
│ report:  DailyReport, PeriodReport, PurchasesReport         │
└───────────────▲──────────────────────────────┬──────────────┘
                │ entities / flow              │ repositories
┌───────────────┴──────────────── data ────────▼──────────────┐
│ Room (25 جدولاً، 16 DAO)  ·  DataStore (إعدادات)            │
│ BackupManager · AttachmentStore · PinManager · AuditLogger  │
└─────────────────────────────────────────────────────────────┘
```

قاعدة صارمة: `domain` لا يستورد أي شيء من `android.*` أو `room.*` (عدا `java.time`) → قابل للاختبار بـ JUnit على JVM.

---

## 4. شجرة ملفات المشروع

```
QatLedger/
├─ settings.gradle.kts
├─ build.gradle.kts                  کتالوج إصدارات (versions) موحّد
├─ gradle/libs.versions.toml
├─ gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/…
├─ keystore.properties.example       لا يُرفع المفتاح الحقيقي
├─ scripts/gen-keystore.sh           توليد مفتاح التوقيع الشخصي مرة واحدة + base64 للأسرار
├─ .github/workflows/
│  ├─ build.yml                      بناء + اختبارات على كل فرع (بدون نشر)
│  └─ release.yml                    على main: APK موقّع → حذف الإصدارات القديمة → نشر
├─ docs/ … (موجود)
└─ app/
   ├─ build.gradle.kts
   ├─ proguard-rules.pro
   └─ src/
      ├─ test/java/ye/qatledger/domain/…        (اختبارات الحسابات)
      └─ main/
         ├─ AndroidManifest.xml                 بدون INTERNET
         ├─ res/{values/strings.xml, values/themes.xml, drawable/, xml/backup_rules.xml,
         │      xml/data_extraction_rules.xml, mipmap-*/ic_launcher}
         └─ java/ye/qatledger/
            ├─ QatApp.kt                        Application + AppContainer
            ├─ MainActivity.kt                  RTL + قفل الدخول + NavHost
            ├─ core/
            │  ├─ money/Money.kt                Long ريال + تنسيق + تحويل عملات
            │  ├─ time/DateUtils.kt             epochDay / Instant / تسميات عربية
            │  ├─ di/AppContainer.kt
            │  └─ util/{Result.kt, Ext.kt, Ids.kt}
            ├─ data/
            │  ├─ local/
            │  │  ├─ QatDatabase.kt
            │  │  ├─ Converters.kt
            │  │  ├─ entity/                   25 كياناً (قسم 5)
            │  │  ├─ relation/                 استعلامات مركّبة
            │  │  ├─ dao/                     16 DAO
            │  │  └─ seed/SeedData.kt           الشركاء الثلاثة + المحاسب + الطرق + التصنيفات + أسعار الصرف
            │  ├─ repository/                  PartnerRepository, PurchaseRepository, SaleRepository,
            │  │                               SupplierRepository, WalletRepository, ExpenseRepository,
            │  │                               DebtRepository, DrawRepository, EquityRepository,
            │  │                               DailyRepository, ReportRepository, SettingsRepository,
            │  │                               ContractRepository, AuditRepository
            │  ├─ backup/BackupManager.kt      ZIP (db + json + مرفقات) + تحقق SHA-256 + استيراد آمن
            │  ├─ files/AttachmentStore.kt
            │  ├─ security/{PinManager.kt, BiometricGate.kt}
            │  ├─ audit/AuditLogger.kt
            │  ├─ export/ReportExporter.kt     نص/MD/CSV/PDF + Intent مشاركة
            │  └─ prefs/SettingsStore.kt       DataStore
            ├─ domain/
            │  ├─ model/                       Partner, Purchase, DailySnapshot, …
            │  ├─ calc/{ProfitCalculator, ReserveManager, ProfitDistributor,
            │  │         SupplierRating, PartnerStatement, ExitSettlement, CrisisEvaluator}
            │  ├─ contract/PartnershipContractGenerator.kt
            │  ├─ report/{DailyReportBuilder, PeriodReportBuilder, PurchasesReportBuilder}
            │  └─ usecase/                     14 حالة استخدام (RecordPurchase, CloseDay, SignDraw, …)
            └─ ui/
               ├─ theme/{ThemeTokens.kt, ThemePresets.kt (8), QatTheme.kt, Type.kt, Blur.kt}
               ├─ navigation/{Destinations.kt, QatNavHost.kt,
               │              NavigationShell.kt, NavStyle.*.kt  ← TopTabs/Bottom/Dock/Side/Rail}
               ├─ components/                  StatCard, LedgerRow, SectionHeader, MoneyText, Field,
               │                               GlassSurface, Badge, SparkBar/BarChart, EmptyState,
               │                               ConfirmDialog, SignaturePad, AttachmentPicker, PeriodChips
               ├─ screens/
               │  ├─ lock/LockScreen.kt
               │  ├─ home/HomeScreen.kt + HomeViewModel.kt
               │  ├─ purchases/{PurchasesScreen, InvoiceDetailScreen, PurchaseFormScreen}
               │  ├─ suppliers/{SuppliersScreen, SupplierDetailScreen, SupplierFormScreen}
               │  ├─ daily/{DailyScreen, DailyClose screen, SaleFormScreen}
               │  ├─ partners/{PartnersScreen, PartnerDetailScreen, CompanyProfileScreen,
               │  │            ContractScreen, DonationScreen}
               │  ├─ draws/{DrawsScreen, DrawFormScreen, SignDrawScreen}
               │  ├─ wallets/{WalletsScreen, ExpensesScreen, ExpenseFormScreen}
               │  ├─ debts/{DebtsScreen, DebtFormScreen}
               │  ├─ reports/{ReportsScreen, PeriodReportScreen, ShareSheetLauncher}
               │  ├─ settings/{SettingsScreen, ThemesScreen, ReserveScreen, ProfitPeriodScreen,
               │  │             ExchangeRatesScreen, BackupScreen, AuditLogScreen, SecurityScreen}
               │  └─ common/{MoneyInput.kt, DateField.kt, MethodPicker.kt}
               └─ vm/CommonViewModelFactory.kt
```

---

## 5. نموذج قاعدة البيانات (ملخص — الـ DDL الكامل في `DATABASE.md`)

### 5.1 رسم العلاقات

```
partners 1─n capital_contributions
partners 1─n partner_equity_entries   (دفتر حقوق الملكية لكل شريك)
partners 1─n draws 1─1 attachments
partners 1─n contract_signatures n─1 contract_versions
partners 1─n sales? (اختياري: مندوب)
suppliers 1─n purchases 1─n purchase_lines
suppliers 1─n debts (علينا)   ·   suppliers 1─n sales (لتقييم الأداء)
purchases 1─n attachments
payment_methods 1─n wallets 1─n wallet_transactions
payment_methods 1─n {sales, expenses, purchases, draws, debt_payments}
expense_categories 1─n expenses
debts 1─n debt_payments
profit_distributions 1─n partner_equity_entries (PROFIT_SHARE / LOSS_SHARE)
daily_closures 1─1 profit_distributions (نفس اليوم)
stock_counts 1─1 daily_closures
audit_log — يشير إلى أي كيان (entity + entity_id)
```

### 5.2 الجداول (25)

| # | الجدول | الغرض | أهم الحقول |
|---|---|---|---|
| 1 | `app_settings` | إعدادات مفتاح/قيمة | `key`, `value` (ثيم، احتياط، فترة توزيع، أسعار صرف، PIN hash, تذكير) |
| 2 | `partners` | الشركاء + المحاسب | `full_name`, `role(PARTNER/ACCOUNTANT)`, `share_weight`, `status`, `phone` |
| 3 | `exchange_rates` | أسعار الصرف بتاريخ | `effective_date`, `sar_to_yer`, `usd_to_yer` |
| 4 | `payment_methods` | كاش/جيب/جوالي/ون كاش/كريمي/أخرى | `name`, `kind`, `icon`, `sort_order` |
| 5 | `wallets` | محافظ مرتبطة بطرق الدفع | `payment_method_id`, `opening_balance` |
| 6 | `wallet_transactions` | دفتر حركات المحافظ | `direction(IN/OUT)`, `amount`, `ref_type`, `ref_id` |
| 7 | `suppliers` | الرعويون/الموردون | `name`, `region`, `phone`, `qat_types`, `rating_manual` |
| 8 | `purchases` | فاتورة شراء قات (رأس) | `invoice_no`, `supplier_id`, `purchase_date`, `qalagi_total`, `total_amount`, `paid_amount`, `due_amount` |
| 9 | `purchase_lines` | بنود الفاتورة (نوع قات/عدد/سعر) | `purchase_id`, `qat_type`, `qalagi_count`, `unit_price`, `line_total` |
| 10 | `sales` | مبيعات اليوم | `sale_date`, `qalagi_count`, `amount`, `payment_method_id`, `supplier_id?`, `is_credit` |
| 11 | `stock_counts` | القات المتبقي | `count_date`, `remaining_qalagi`, `unit_cost`, `remaining_value`, `disposition(LOSS/CARRY)` |
| 12 | `expense_categories` | مواصلات/أكل/إيجار/أخرى | `name`, `icon` |
| 13 | `expenses` | مصاريف تشغيلية (سجل مستقل) | `expense_date`, `category_id`, `amount`, `payment_method_id`, `paid_from_reserve` |
| 14 | `debts` | «لنا» / «علينا» | `direction(RECEIVABLE/PAYABLE)`, `counterparty_name`, `amount`, `paid_amount`, `due_date`, `status` |
| 15 | `debt_payments` | سداد جزئي/كلي | `debt_id`, `amount`, `paid_at`, `payment_method_id` |
| 16 | `capital_contributions` | رأس المال (أولي/إضافي/تبرع من الأرباح) | `partner_id`, `amount`, `source` |
| 17 | `profit_distributions` | لقطة توزيع فترة/يوم | `period_type`, `net_profit`, `reserve_topup`, `distributable`, `per_partner_share`, `remainder` |
| 18 | `partner_equity_entries` | دفتر حقوق الملكية (المصدر الوحيد للأرصدة) | `partner_id`, `entry_type`, `amount_signed`, `ref_type`, `ref_id` |
| 19 | `draws` | السحوبات/التحويلات + الحالة + التوقيع | `partner_id`, `amount`, `draw_type`, `status`, `signed_at`, `signature_hash`, `attachment_id` |
| 20 | `daily_closures` | إقفال اليوم (مقفول نهائياً) | `close_date UNIQUE`, `opening_cash`, `cash_sales`, `purchases_total`, `expenses_total`, `reserve_topup`, `net_profit`, `report_snapshot`, `is_locked` |
| 21 | `contract_versions` | نسخ العقد المولّدة | `version_no`, `payload_json`, `hash`, `city` |
| 22 | `contract_signatures` | توقيع كل شريك | `contract_version_id`, `partner_id`, `method`, `hash` (فريد لكل ثنائي) |
| 23 | `audit_log` | كل تعديل/حذف/إقفال/توقيع/استيراد | `entity`, `entity_id`, `action`, `before_json`, `after_json`, `created_at` |
| 24 | `attachments` | صور المستندات (مسار داخلي خاص) | `owner_type`, `owner_id`, `relative_path`, `mime`, `size_bytes` |
| 25 | `backup_log` | تصدير/استيراد النسخ | `kind`, `file_name`, `checksum_sha256`, `schema_version` |

**بيانات أولية (Seed) مرة واحدة عند أول تشغيل:**
- الشركاء: يوسف عادل عبد الرحيم الحمزي، مروان، محمد (ثلاثة أوزان متساوية) + المحاسب (مستخدم التطبيق).
- طرق الدفع: نقد، جيب، جوالي، ون كاش، كريمي، أخرى — ومحافظ مقابلة للأربع الإلكترونية.
- تصنيفات المصاريف: مواصلات، أكل، إيجار، أخرى.
- أسعار الصرف: 1 ر.س = 140 ر.ي، 1$ = 530 ر.ي.
- الاحتياطي: ثابت، وفترة التوزيع: يومي، والثيم: «زجاج محيط فاتح» (الثيم الافتراضي في النموذج).

---

## 6. قواعد الحساب (المصدر: `domain/calc`)

### 6.1 الإقفال اليومي

```
COGS        = مجموع مشتريات اليوم − قيمة القات المتبقي المرحَّل
إجمالي      = المبيعات (كاش + محافظ + آجل محصَّل)
ربح تشغيلي  = إجمالي − COGS − المصاريف التشغيلية
topup       = clamp(reserve_target − reserve_balance, 0, max(ربح تشغيلي, 0))
صافي        = ربح تشغيلي − topup
نصيب شريك   = صافي ÷ 3   (+ الباقي 0..2 للأول بالترتيب)
```

مثال (خسارة فورية):
`40 علاقي × 1,200 = 48,000` مشتريات · مبيعات `96,000` · مصاريف `4,200` · متبقٍ `3` علاقي × 1,200 = `3,600` خسارة.
→ COGS = 48,000 (المتبقي غير مرحّل فالخسارة داخله) · ربح تشغيلي = 96,000 − 48,000 − 4,200 = **43,800** · احتياط من 15,000 إلى 20,000 → **5,000** · صافي = **38,800** · لكل شريك **12,933** والباقي **1** للأول → 12,934 / 12,933 / 12,933.

نفس المثال مع «ترحيل»: COGS = 48,000 − 3,600 = 44,400 → ربح تشغيلي = 47,400 · صافي = 42,400 · لكل شريك 14,133 (والباقي 1) — ويُرحَّل مخزون 3,600 لليوم التالي.

> ملاحظة شفافية: الخسارة تُعرض كسطر مستقل في تقرير اليوم، لكنها **لا تُخصم مرتين** — الترحيل هو الفرق الوحيد.

### 6.2 أرصدة الشريك

```
الرصيد        = Σ partner_equity_entries.amount_signed
رأس المال     = CAPITAL_IN + CAPITAL_DONATION(تبرعه) − CAPITAL_SETTLEMENT
الأرباح       = PROFIT_SHARE − LOSS_SHARE − DONATION − PENALTY
المسحوبات     = Σ draws (PENDING_SIGNATURE + APPROVED)
المتاح        = الرصيد − سحوبات معلّقة
```
- سقف السحب = الرصيد المتاح (مع تحذير لا يمنع عند تجاوزه، بقرار المحاسب، ويُسجَّل).
- «تبرع لرأس المال» = قيدان: `DONATION` (خصم من أرباحه) + `CAPITAL_DONATION` (إضافة لرأسماله).

### 6.3 تقييم الرعوي (حسب أداء المبيعات)

| المؤشر | الوزن |
|---|---|
| متوسط سعر بيع العلاقية المنسوبة له | 40% |
| نسبة التصريف (المباع ÷ المشترى منه) | 35% |
| نسبة المتبقي كخسارة | 15% |
| انتظام التوريد (عدد الأيام) | 10% |

يُعرض كنجوم 1–5 مع تفصيل الأرقام + `rating_manual` يظهر بجانبه ولا يستبدل الحساب (لاستيعاب المعرفة الشخصية للمحاسب).

### 6.4 السيولة والأزمة (بند الانسحاب)

```
السيولة = كاش + أرصدة المحافظ
الالتزامات = ديون «علينا» المستحقة + مشتريات غير مسددة + احتياط مطلوب
crisisMode = يدوي (المحاسب) + سبب + تاريخ، ويُقيَّم معروضاً:
             سيولة < التزامات  أو  خسائر 7 أيام متتالية
تسوية الانسحاب = 50% من رأس مال الشريك، تُدفع فقط إذا crisisMode=false
                 و(السيولة − الالتزامات) ≥ المبلغ
```

---

## 7. الثيمات وطبقة التصميم

- `ThemePresets.kt` يترجم `docs/themes.json` حرفياً إلى `ThemeTokens` (خلفية/تدرج، سطح، حدود، لونان أساسيان، انحناء، ظل، نمط تنقل، blur).
- `QatTheme` يوفر `LocalThemeTokens` + `MaterialTheme` مشتقاً (ColorScheme + Shapes) فيتغيّر كل شيء فوراً من `SettingsStore.themeId` (StateFlow → `collectAsState`).
- **أنماط التنقل الخمسة** كـ `NavigationShell` قابل للتبديل: `TopTabs` (نيون/ذهبي)، `BottomBar` (زجاج فاتح/غروب)، `FloatingDock` (أورورا/بنفسجي)، `SideDrawer` (مينيمال، 176dp ينكمش إلى 54dp)، `IconRail` (نيومورفيزم، 64dp).
- **Blur**: على API ≥ 31 → `Modifier.blur()`/سطح زجاجي حقيقي؛ على API 26–30 → بديل شبه شفاف (Surface بلون أبيض/داكن بـ 18–25% ألفا + حد داخلي 1dp) — وهذا مطبّق في `Blur.kt` بتعليق واضح.
- الشاشات تُبنى من مكونات موحّدة (`StatCard`, `LedgerRow`, `SectionHeader`…) فتأخذ شكل أي ثيم تلقائياً.
- الخط: خط النظام (Noto Kufi/Naskh حسب الجهاز) + `Monospace` لثيم نيون و`Serif` للذهبي، كما في `themes.json` (`--ff`).
- أيقونات: `material-icons-extended` (مضمّنة أوفلاين) — لا صور من الشبكة إطلاقاً.

---

## 8. الشاشات والمسارات (~30)

| المسار | الشاشة | ملاحظات |
|---|---|---|
| `lock` | قفل الدخول | PIN + بصمة، تظهر قبل أي شيء إن كان القفل مفعلاً |
| `home` | الرئيسية | 4 بطاقات إحصائية + آخر 7 أيام (رسم) + أزرار سريعة: شراء/مصروف/سحب/بيع + تنبيهات (سحوبات معلّقة، ديون مستحقة، احتياط ناقص) |
| `purchases` → `invoice/{id}` → `purchase/new` | المشتريات + تفاصيل الفاتورة الإلكترونية + نموذج (إجمالي تلقائي، ربط رعوي، دفعة الآن/آجل) | الضغط على فاتورة يفتح تفاصيلها + رابط الرعوي |
| `suppliers` → `supplier/{id}` → `supplier/new` | الرعويون + تفاصيل (فواتيره، مستحقاته، تقييمه، تواصل، «شراء منه»، «تسديد») | |
| `daily` → `sale/new` | اليومية: كاش، قات متبقٍ، مشتريات، سحوبات كل شريك، ربح/خسارة، احتياط، توزيع، **إقفال اليوم** | الإقفال يفتح ورقة مشاركة التقرير |
| `partners` → `partner/{id}` → `company` → `contract` | الشركاء، تفاصيل شريك، ملف الشركة ككل، عقد الشراكة + توقيع | |
| `draws` → `draw/new` → `draw/{id}/sign` | السجل الكامل، الحالة، المرفقات، التوقيع | |
| `wallets` (محافظ) + `expenses` ضمن تبويب واحد | أرصدة المحافظ + مصاريف اليوم + نموذج مصروف | |
| `debts` | تبويبان «لنا»/«علينا» + نموذج دين + سداد | |
| `reports` → `report/period` | أكوارد + مشتريات + لكل شريك + فترات + تصدير/مشاركة + رسوم مقارنة | |
| `settings` → `themes` / `reserve` / `profit-period` / `rates` / `backup` / `audit` / `security` | صفوف عادية؛ «الثيم» صف يعرض الاسم الحالي ويفتح شاشة كاملة لـ 8 بطاقات معاينة | |

كل شاشات التفاصيل تعمل بضغطة كاملة على الصف (`LedgerRow` قابل للنقر + سهم).

---

## 9. GitHub Actions

**`.github/workflows/build.yml`** (كل الفروع): JDK 17 → Gradle cache → `./gradlew lintDebug testDebugUnitTest assembleDebug` → رفع APK كـ artifact. هذا هو «المترجم» أثناء التطوير.

**`.github/workflows/release.yml`** (push على `main` أو tag):
1. `setup-java 17` + cache.
2. فك قاعدة المفتاح من `secrets.KEYSTORE_BASE64` إلى `app/release.jks`، وكتابة `keystore.properties` من الأسرار.
3. `./gradlew assembleRelease -PversionName=1.0.${{ github.run_number }} -PversionCode=${{ github.run_number }}`.
4. حذف **كل** الإصدارات والوسوم السابقة (`gh release list` + `gh api -X DELETE`).
5. `gh release create v1.0.$n app/build/outputs/apk/release/app-release.apk` مع ملاحظات عربية + checksum SHA-256.

**الأسرار المطلوبة:** `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
`scripts/gen-keystore.sh` يولّد المفتاح محلياً مرة واحدة ويطبع base64 — **احفظه للأبد**، لأن فقدانه يمنع التحديث فوق نسخة مثبتة.

---

## 10. خطة التنفيذ على مراحل (مع معايير قبول)

| المرحلة | المحتوى | معيار القبول |
|---|---|---|
| **0. الهيكل** (أولاً بعد موافقتك) | Gradle + CI + الثيمات الثمانية + الهيكل التنقّلي + Room كامل (25 جدولاً) + Seed + شاشة رئيسية تجريبية | CI أخضر، APK يُنزَّل من artifact، الثيمات تتغيّر فوراً |
| **1. العمليات اليومية** | مشتريات + فواتير + رعويون + مبيعات + محافظ + مصاريف + اليومية والإقفال | إقفال يوم كامل بأرقام صحيحة + اختبارات وحدة للحسابات |
| **2. الشركاء والحقوق** | أرباح/خسائر، سحوبات + توقيع، تبرعات، مديونيات، ملف الشركة | كشف شريك يطابق الدفتر، لا سحب بدون قيد |
| **3. التقارير والعقد** | تقارير/تصدير/مشاركة + رسوم + عقد مولّد + توقيعات | تصدير CSV/PDF يعمل أوفلاين، العقد مطابق للبيانات |
| **4. الإعدادات والأمان** | شاشة الثيمات النهائية، نسخ احتياطي/استيراد، PIN/بصمة، سجل تدقيق، تذكير، أسعار صرف | استيراد يعيد كل شيء بسلامة checksum |
| **5. الصقل والإصدار** | RTL/تنسيق/أداء، اختبارات شاملة، إصدار `v1.0.0` موقّع | كل الشاشات بلا مكان فارغ، Release منشور |

كل مرحلة = دفع واحد على فرع واحد + PR، وتُراجع في المعاينة قبل الانتقال.

---

## 10.1 حالة المرحلة 0 (محدّثة)

| العنصر | الحالة | الإثبات |
|---|---|---|
| البناء الكامل (Kotlin + Compose + Room/KSP) | ✅ | تشغيل CI رقم 47274918140 ناجح، APK بحجم 17.3MB |
| اختبارات الحسابات | ✅ | 8 اختبارات تمر (`testDebugUnitTest`) |
| قاعدة البيانات 25 جدولاً / 21 DAO | ✅ | تُولَّد مخطّطات Room بنجاح في CI |
| الثيمات الثمانية + أنماط التنقل الخمسة | ✅ | `ThemePresets` · `NavigationShell` · `ThemesScreen` |
| شاشات: الرئيسية، الشركاء، المحافظ، الإعدادات، الثيمات | ✅ | مربوطة بتدفقات Room حقيقية |
| لا صلاحية إنترنت | ✅ | `AndroidManifest.xml` بدون `INTERNET` |
| bootstrap الخاصة بـ Gradle wrapper | استُبدل | CI يستخدم Gradle 8.7 مثبتاً مباشرة (لا ملفات ثنائية في المستودع) |

### دروس من أول دورة CI (للمرحلة القادمة)
1. `pluginManagement` يجب أن يتضمن `google()` بلا مرشّحات، وإلا لا يُحلّ `androidx.databinding` (تبعية AGP).
2. **لا تُسمَّ أي دالة DAO باسم `void`** — كلمة محجوزة في Java، وRoom يولّد كود Java فيفشل الترجمة.
3. Room 2.6 + KSP يرفض أي عدم تطابق في nullability بين المحوّل والحقل.
4. سجلات Actions غير قابلة للتنزيل في هذه البيئة، لذلك يُحوّل الـ CI أخطاء المترجم إلى **Annotations** على مستوى السطر.

## 10.2 جدول المراحل المنفّذة (محدّث)

| المرحلة | الوسم | المحتوى | حالة CI |
|---|---|---|---|
| 0 | — | Gradle/Room/DI/الثيمات/هيكل التنقل/الرئيسية/الشركاء/المحافظ/الإعدادات | ✅ |
| 1 | `v0.2.0-stage1` | المشتريات + الرعويون والتقييم + اليومية والإقفال + الديون (لنا/علينا) + السحوبات والتوقيع + المصاريف | ✅ 47277583875 |
| 2 | `v0.3.0-stage2` | ملف الشريك + الاستحقاق حسب فترة التوزيع + التبرع/رأس المال + ملف الشركة + العقد المولّد + سجل التدقيق | ✅ 47280646112 |
| 3 | `v0.4.0-stage3` | تقارير الفترة/المشتريات/الشركاء + رسم المقارنة + تصدير CSV ومشاركة | ✅ 47281274492 |
| 4 | `v0.5.0-stage4` | نسخ احتياطي ZIP بتحقق checksum + قفل PIN/بصمة + تذكير يومي + مستندات + مؤشرات الأزمة + أسعار الصرف | ✅ 47283483597 |
| 5 | `v0.6.0-stage5` | إضافة سريعة فعّالة من الرئيسية + حاسبة تسوية الانسحاب في ملف الشريك | ✅ 47284151209 |
| 6 | `v0.7.0-stage6` | بيانات تجريبية اختيارية موسومة + مستندات الفواتير + توثيق | ✅ 47286485015 |

### ما يتبقى بعد المرحلة 6 (شفافية)
1. **نشر APK الموقّع**: يحتاج الأسرار الأربعة (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) في إعدادات المستودع. ملف `release.yml` جاهز: يبني، يحذف كل الإصدارات السابقة، ثم ينشر إصداراً واحداً.
2. **إشعار «تقرير يومي تلقائي»**: عند إقفال اليوم يُبنى نص التقرير داخل `daily_closures.reportSnapshot` ويُتاح زر مشاركة فوري؛ الإرسال التلقائي بلا إنترنت غير ممكن تقنياً (يحتاج خدمة خارجية).
3. **مصادرة أرباح الخيانة (A10)**: الدالة والقرار موثّقان، ويُنفّذان يدوياً من ملف الشريك بقيود `PENALTY` بعد تأكيد المحاسب — لم تُبنَ شاشة مستقلة لها.

## 11. المخاطر والحدود (بصراحة)

1. **لا أستطيع ترجمة الكود داخل هذه البيئة**: لا JDK ولا Android SDK، والشبكة مسموحة إلى GitHub فقط (Maven/Google محجوبان). لذلك:
   - CI هو المترجم الفعلي، وأضفت `build.yml` على كل فرع لالتقاط الأخطاء مبكراً قبل الدمج.
   - وقد تحقّق ذلك: ثلاث دورات CI كشفت أربعة أخطاء حقيقية (مستودعات AGP، بناء Flow، أقواس، `void` في DAO) وأُصلحت كلها حتى صار البناء أخضر.
   - إصدارات المكتبات مثبّتة في `libs.versions.toml` (AGP 8.5.2 / Gradle 8.7 / Kotlin 2.0.21 / Compose BOM 2024.09.03 / Room 2.6.1 / minSdk 26 / targetSdk 34).
   - `gradle-wrapper.jar` يُجلب مرة واحدة من مستودع Gradle على GitHub (المسموح)، وإن فشل، الـ workflow يستخدم `gradle 8.7` مباشرة.
2. **الإرسال التلقائي للتقارير** غير ممكن بلا إنترنت كما وضّحنا (A15): توليد + ورقة مشاركة بضغطة.
3. **البصمة** تعمل كقفل دخول فقط، لا كتوقيع تشفيري (Android لا يوفّر ذلك لتطبيق غير بنكي).
4. **بند العقد** تنظيمي عام داخل التطبيق، وليس بديلاً عن محامٍ مرخّص في اليمن — تظهر الملاحظة داخل الشاشة وفي التقرير المصدَّر.
5. **حجم العمل**: ~10 آلاف سطر. سأنجزها على المراحل أعلاه، ولن أدّعي أن شيئاً «يعمل» قبل أن يمرّ الـ CI ويُثبَت في المعاينة.

---

## 12. ما أحتاج قرارك فيه الآن

انظر الأسئلة الأربعة المرسلة مع هذه الخطة (تسجيل المبيعات، أساس الربح، فترة الاستحقاق، والبدء بالمرحلة 0). وبعدها أبدأ فوراً بالمرحلة 0 على فرع العمل الحالي.
