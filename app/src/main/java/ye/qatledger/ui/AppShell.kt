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
        Dest.PURCHASES -> PurchasesScreen(container)
        Dest.SUPPLIERS -> SuppliersScreen(container)
        Dest.DAILY -> DailyScreen(container)
        Dest.PARTNERS -> PartnersScreen(container)
        Dest.DEBTS -> DebtsScreen(container)
        Dest.DRAWS -> DrawsScreen(container)
        Dest.WALLETS -> WalletsScreen(container)
        Dest.REPORTS -> ReportsScreen(container)
        Dest.SETTINGS -> SettingsScreen(settings, container, onOpenThemes)
    }
}
