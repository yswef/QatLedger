package ye.qatledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.repository.AppSettings
import ye.qatledger.ui.components.AppBackground
import ye.qatledger.ui.navigation.Dest
import ye.qatledger.ui.navigation.NavigationShell
import ye.qatledger.ui.screens.home.HomeScreen
import ye.qatledger.ui.screens.partners.PartnersScreen
import ye.qatledger.ui.screens.placeholder.ComingSoonScreen
import ye.qatledger.ui.screens.settings.SettingsScreen
import ye.qatledger.ui.screens.themes.ThemesScreen
import ye.qatledger.ui.screens.wallets.WalletsScreen
import ye.qatledger.ui.theme.QatTheme
import ye.qatledger.ui.theme.ThemePresets

/**
 * الغلاف: يقرأ الثيم المحفوظ من قاعدة البيانات ويطبّقه فوراً،
 * ثم يبني الهيكل التنقّلي المناسب للثيم والشاشة المطلوبة.
 *
 * حالة التنقل محلية الآن (Stage 0)؛ ستُستبدل بـ navigation-compose
 * بإضافة المسارات الفرعية في المرحلة 1 بدون تغيير هذا الملف.
 */
@Composable
fun QatAppShell(container: AppContainer) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val preset = ThemePresets.byId(settings.themeId)

    var current by remember { mutableStateOf(Dest.HOME) }
    var showThemes by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    QatTheme(preset = preset) {
        AppBackground {
            if (showThemes) {
                ThemesScreen(
                    currentThemeId = preset.id,
                    onBack = { showThemes = false },
                    // يُحفظ في القاعدة ثم يعود عبر التدفق فيُطبَّق فوراً
                    onPick = { id -> scope.launch { container.settings.setTheme(id) } }
                )
            } else {
                NavigationShell(
                    preset = preset,
                    current = current,
                    onSelect = { current = it }
                ) { _ ->
                    ScreenHost(
                        dest = current,
                        settings = settings,
                        container = container,
                        onOpenThemes = { showThemes = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenHost(
    dest: Dest,
    settings: AppSettings,
    container: AppContainer,
    onOpenThemes: () -> Unit
) {
    when (dest) {
        Dest.HOME -> HomeScreen(container)
        Dest.PARTNERS -> PartnersScreen(container)
        Dest.WALLETS -> WalletsScreen(container)
        Dest.SETTINGS -> SettingsScreen(settings, container, onOpenThemes)
        Dest.PURCHASES -> ComingSoonScreen(
            title = "المشتريات",
            icon = "🧺",
            lines = listOf(
                "فاتورة شراء إلكترونية: رعوي، نوع القات، عدد العلاقي، سعر العلاقية، إجمالي تلقائي.",
                "دفع كامل أو جزئي، والباقي يصبح ديناً «علينا» على المورد تلقائياً.",
                "الضغط على أي فاتورة يفتح تفاصيلها ورابط ملف الرعوي.",
                "الشاشة والنموذج مبنيان في المرحلة 1."
            )
        )
        Dest.SUPPLIERS -> ComingSoonScreen(
            title = "الرعويون والموردون",
            icon = "🌿",
            lines = listOf(
                "بيانات التواصل، المنطقة، أنواع القات، وتقييم محسوب من أداء المبيعات.",
                "ملف كل رعوي: فواتيره، مستحقاته، وزر «شراء منه» و«تسديد».",
                "يصل في المرحلة 1."
            )
        )
        Dest.DAILY -> ComingSoonScreen(
            title = "اليومية وإقفال اليوم",
            icon = "📒",
            lines = listOf(
                "كاش متبقٍ، قات متبقٍ (خسارة فورية أو ترحيل)، مشتريات، سحوبات، احتياط، توزيع.",
                "حساب الربح على أساس تكلفة البضاعة المباعة كما اخترت.",
                "إقفال اليوم يولّد تقرير المشاركة ويقفل اليوم نهائياً.",
                "يصل في المرحلة 1 بعد اعتمادك للمرحلة 0."
            )
        )
        Dest.DEBTS -> ComingSoonScreen(
            title = "المديونيات",
            icon = "💸",
            lines = listOf(
                "واجهتان منفصلتان: «لنا» و«علينا» مع تاريخ استحقاق وحالة سداد جزئي.",
                "سداد دين يُسجَّل في المحفظة المستخدمة تلقائياً."
            )
        )
        Dest.DRAWS -> ComingSoonScreen(
            title = "السحوبات",
            icon = "🧾",
            lines = listOf(
                "كل سحب يُسجَّل فوراً بحالة «بانتظار التوقيع» ويُخصم من الرصيد المتاح.",
                "التوقيع داخل التطبيق يعتمد على بند العقد (بالتراضي بين الشركاء).",
                "مرفق صورة مستند اختياري + طريقة الدفع."
            )
        )
        Dest.REPORTS -> ComingSoonScreen(
            title = "التقارير والرسوم",
            icon = "📊",
            lines = listOf(
                "تقرير مشتريات، تقرير لكل شريك، تقرير فترات، ومقارنة أيام/أسابيع/أشهر.",
                "تصدير/مشاركة نصية أو CSV وPDF، مع سطر مزدوج العملة (ر.ي / ر.س / $)."
            )
        )
    }
}
