package ye.qatledger.ui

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
import ye.qatledger.ui.screens.daily.DailyScreen
import ye.qatledger.ui.screens.debts.DebtsScreen
import ye.qatledger.ui.screens.draws.DrawsScreen
import ye.qatledger.ui.screens.purchases.PurchasesScreen
import ye.qatledger.ui.screens.reports.ReportsScreen
import ye.qatledger.ui.screens.suppliers.SuppliersScreen
import ye.qatledger.ui.screens.settings.SettingsScreen
import ye.qatledger.ui.screens.settings.ThemesScreen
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
    // إدخال سريع من الرئيسية: يفتح الشاشة الفرعية المناسبة داخل التبويب المعني
    var quick by remember { mutableStateOf<ye.qatledger.ui.screens.home.QuickAdd?>(null) }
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
                        quick = quick,
                        onOpenThemes = { showThemes = true },
                        onQuickAdd = { q ->
                            quick = q
                            current = when (q) {
                                ye.qatledger.ui.screens.home.QuickAdd.PURCHASE -> Dest.PURCHASES
                                ye.qatledger.ui.screens.home.QuickAdd.SALE -> Dest.DAILY
                                ye.qatledger.ui.screens.home.QuickAdd.EXPENSE -> Dest.WALLETS
                                ye.qatledger.ui.screens.home.QuickAdd.DRAW -> Dest.DRAWS
                            }
                        },
                        onQuickConsumed = { quick = null }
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
    quick: ye.qatledger.ui.screens.home.QuickAdd?,
    onOpenThemes: () -> Unit,
    onQuickAdd: (ye.qatledger.ui.screens.home.QuickAdd) -> Unit,
    onQuickConsumed: () -> Unit
) {
    when (dest) {
        Dest.HOME -> HomeScreen(container, onQuickAdd = onQuickAdd)
        Dest.PURCHASES -> PurchasesScreen(container, openFormOnStart = quick == ye.qatledger.ui.screens.home.QuickAdd.PURCHASE, onQuickConsumed = onQuickConsumed)
        Dest.SUPPLIERS -> SuppliersScreen(container)
        Dest.DAILY -> DailyScreen(container, openSalesOnStart = quick == ye.qatledger.ui.screens.home.QuickAdd.SALE, onQuickConsumed = onQuickConsumed)
        Dest.PARTNERS -> PartnersScreen(container)
        Dest.DEBTS -> DebtsScreen(container)
        Dest.DRAWS -> DrawsScreen(container, openFormOnStart = quick == ye.qatledger.ui.screens.home.QuickAdd.DRAW, onQuickConsumed = onQuickConsumed)
        Dest.WALLETS -> WalletsScreen(container, openExpenseOnStart = quick == ye.qatledger.ui.screens.home.QuickAdd.EXPENSE, onQuickConsumed = onQuickConsumed)
        Dest.REPORTS -> ReportsScreen(container)
        Dest.SETTINGS -> SettingsScreen(settings, container, onOpenThemes)
    }
}
