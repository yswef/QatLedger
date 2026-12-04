package ye.qatledger.ui.screens.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ye.qatledger.core.di.AppContainer
import ye.qatledger.ui.components.ComingSoonScreenPlaceholder

/**
 * التقارير: تُبنى في المرحلة 3 (تقرير الفترات، مقارنة الأداء، التصدير/المشاركة).
 * الشاشة موجودة الآن كي لا يكون أي زر في التنقل ميتاً.
 */
@Composable
fun ReportsScreen(container: AppContainer) {
    ComingSoonScreenPlaceholder(
        title = "التقارير",
        icon = "📊",
        lines = listOf("سيُستبدل في المرحلة 3 بتقرير الفترات ومقارنة الأداء والتصدير."),
        modifier = Modifier
    )
}
