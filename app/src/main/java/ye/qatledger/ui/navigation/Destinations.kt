package ye.qatledger.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * مسارات التنقل الرئيسية (10 مسارات كما في docs/UI.md).
 * الشاشات الفرعية تُفتح فوقها في المرحلة التالية، بنفس الهيكل.
 */
enum class Dest(
    val key: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "الرئيسية", Icons.Rounded.Home),
    PURCHASES("purchases", "المشتريات", Icons.Rounded.ShoppingBasket),
    SUPPLIERS("suppliers", "الرعويون", Icons.Rounded.Storefront),
    DAILY("daily", "اليومية", Icons.Rounded.EventNote),
    PARTNERS("partners", "الشركاء", Icons.Rounded.Groups),
    DEBTS("debts", "المديونيات", Icons.Rounded.ReceiptLong),
    DRAWS("draws", "السحوبات", Icons.Rounded.Payments),
    WALLETS("wallets", "المحافظ", Icons.Rounded.AccountBalanceWallet),
    REPORTS("reports", "التقارير", Icons.Rounded.BarChart),
    SETTINGS("settings", "الإعدادات", Icons.Rounded.Settings);

    companion object {
        fun of(key: String?): Dest = entries.firstOrNull { it.key == key } ?: HOME
    }
}
