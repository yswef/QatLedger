package ye.qatledger.ui.screens.markets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.data.local.entity.MarketEntity
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/** الأسواق: لكل يوم سوقه، وتُبنى منه الإحصاءات (التبديل يوماً بيوم مسموح) */
@Composable
fun MarketsScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val markets by container.database.marketDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val closures by container.database.closureDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("الأسواق", "سوق كل يوم + إحصاءاته", onBack)
        Column(Modifier.padding(14.dp)) {
            if (markets.isEmpty()) EmptyState("لا أسواق مسجّلة", "أضف أسواقك: السوق المركزي، سوق الخميس…")
            markets.forEach { m ->
                val days = closures.filter { it.marketId == m.id }
                val sales = days.sumOf { it.cashSalesTotal + it.walletSalesTotal + it.creditSalesTotal }
                val net = days.sumOf { it.netProfit }
                LedgerRow(
                    title = m.name,
                    subtitle = "${days.size} يوم · مبيعات ${Money.compact(sales)} · صافي ${Money.compact(net)}",
                    value = if (days.isEmpty()) "—" else Money.compact(sales / days.size),
                    valueColor = t.primary,
                    showChevron = false
                )
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("＋ إضافة سوق", Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(8.dp))
            NoteBox("يُختار السوق عند إقفال اليوم من شاشة اليومية. الإحصاءات التفصيلية في التقارير ← إحصاء الأسواق.")
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var region by remember { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = { adding = false }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radius))
                    .background(t.surfaceSolid).padding(16.dp)
            ) {
                Text("سوق جديد", style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                QatTextField("اسم السوق", name, { name = it })
                Spacer(Modifier.height(6.dp))
                QatTextField("المنطقة (اختياري)", region, { region = it })
                Spacer(Modifier.height(12.dp))
                PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                    scope.launch {
                        container.database.marketDao().insert(
                            MarketEntity(name = name.trim(), region = region.ifBlank { null }, createdAt = System.currentTimeMillis())
                        )
                        adding = false
                    }
                }
                Spacer(Modifier.height(6.dp))
                SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = { adding = false })
            }
        }
    }
}
