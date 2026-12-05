package ye.qatledger.ui.screens.wallets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * المحافظ والمصاريف: أرصدة المحافظ الإلكترونية منفصلة عن الكاش،
 * وسجل مصاريف اليوم أسفلها. كل رصيد محسوب من دفتر الحركات + الرصيد الافتتاحي.
 */
@Composable
fun WalletsScreen(
    container: AppContainer,
    openExpenseOnStart: Boolean = false,
    onQuickConsumed: () -> Unit = {}
) {
    val t = LocalThemeTokens.current
    var showExpenses by remember { mutableStateOf(openExpenseOnStart) }
    LaunchedEffect(openExpenseOnStart) { if (openExpenseOnStart) onQuickConsumed() }
    if (showExpenses) {
        ExpensesScreen(container, onBack = { showExpenses = false })
        return
    }
    val wallets by container.database.paymentDao().observeWallets().collectAsStateWithLifecycle(initialValue = emptyList())
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    val balances by container.database.paymentDao().observeAllBalances().collectAsStateWithLifecycle(initialValue = emptyList())
    val expenses by container.database.expenseDao().observeByDate(DateUtils.today()).collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by container.database.expenseDao().observeCategories().collectAsStateWithLifecycle(initialValue = emptyList())

    val methodById = methods.associateBy { it.id }
    val balanceById = balances.associate { it.walletId to it.balance }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("المحافظ والمصاريف", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text(
            "المحافظ الإلكترونية منفصلة عن النقد · كل رصيد يُحسب من حركاته",
            style = MaterialTheme.typography.bodySmall, color = t.muted
        )

        SectionHeader("أرصدة المحافظ")
        wallets.filter { !it.isCash }.forEach { w ->
            val method = methodById[w.paymentMethodId]
            val balance = (balanceById[w.id] ?: 0) + w.openingBalance
            LedgerRow(
                title = method?.name ?: "محفظة",
                subtitle = "محفظة إلكترونية",
                value = Money.format(balance) + " ر.ي",
                valueColor = if (balance > 0) t.primary else t.muted,
                leading = { AvatarCircle("👛", "#6366F1") },
                showChevron = false
            )
        }
        val totalWallets = wallets.filter { !it.isCash }.sumOf { (balanceById[it.id] ?: 0) + it.openingBalance }
        Hairline()
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("إجمالي المحافظ", color = t.muted, style = MaterialTheme.typography.titleSmall)
            Text(
                Money.format(totalWallets) + " ر.ي",
                color = t.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
            )
        }

        SectionHeader("النقد", "منفصل عن المحافظ")
        wallets.filter { it.isCash }.forEach { w ->
            val method = methodById[w.paymentMethodId]
            val balance = (balanceById[w.id] ?: 0) + w.openingBalance
            LedgerRow(
                title = method?.name ?: "الكاش",
                subtitle = "النقد في الصندوق",
                value = Money.format(balance) + " ر.ي",
                leading = { AvatarCircle("💵", "#2F7D5A") },
                showChevron = false
            )
        }

        SecondaryButton("سجل المصاريف الكامل", Modifier.fillMaxWidth()) { showExpenses = true }
        Spacer(Modifier.height(8.dp))
        SectionHeader("مصاريف اليوم", DateUtils.arabicFull(DateUtils.today()))
        if (expenses.isEmpty()) {
            EmptyState("لا مصاريف مسجَّلة اليوم", "تُسجَّل من نموذج المصروف وتُخصم من ربح اليوم")
        }
        val catById = categories.associateBy { it.id }
        expenses.forEach { e ->
            LedgerRow(
                title = catById[e.categoryId]?.name ?: "مصروف",
                subtitle = e.description ?: "بدون وصف",
                value = Money.format(e.amount),
                valueColor = Color(0xFFD93036),
                showChevron = false
            )
        }
        val totalExpenses = expenses.filter { !it.paidFromReserve }.sumOf { it.amount }
        if (expenses.isNotEmpty()) {
            Hairline()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("إجمالي مصاريف اليوم", color = t.muted, style = MaterialTheme.typography.titleSmall)
                Text(Money.format(totalExpenses) + " ر.ي", color = Color(0xFFD93036), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
