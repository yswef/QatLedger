package ye.qatledger.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** غلاف صغير حول شاشة «قيد الإنشاء» لتفادي تكرار الاستيراد */
@Composable
fun ComingSoonScreenPlaceholder(
    title: String,
    icon: String,
    lines: List<String>,
    modifier: Modifier = Modifier
) {
    ye.qatledger.ui.screens.placeholder.ComingSoonScreen(title = title, icon = icon, lines = lines)
}
