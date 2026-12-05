package ye.qatledger.ui.screens.wallets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * المصاريف التشغيلية: سجل مستقل عن فاتورة القات، لكنه يُخصم من ربح نفس اليوم.
 * البنود: مواصلات، أكل، إيجار، أخرى (قابلة للإضافة).
 */
@Composable
fun ExpensesScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val rows by container.ledger.observeExpenseRows(DateUtils.today()).collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by container.database.expenseDao().observeCategories().collectAsStateWithLifecycle(initialValue = emptyList())
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    var categoryIndex by remember { mutableIntStateOf(0) }
    var methodIndex by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val value = Money.parseInput(amount) ?: 0
    val total = rows.filter { !it.expense.paidFromReserve }.sumOf { it.expense.amount }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("المصاريف التشغيلية", "تُخصم من ربح اليوم قبل التوزيع", onBack)
        Column(Modifier.padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("مصاريف اليوم", Money.compact(total), modifier = Modifier.weight(1f), accent = Color(0xFFD93036))
                StatCard("عدد البنود", "${rows.size}", modifier = Modifier.weight(1f))
            }
            SectionHeader("إضافة مصروف")
            if (categories.isEmpty()) {
                EmptyState("لا تصنيفات")
            } else {
                LabeledChoices("البند", categories.map { it.name }, categoryIndex.coerceIn(0, categories.lastIndex)) { categoryIndex = it }
                Spacer(Modifier.height(10.dp))
                QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0")
                Spacer(Modifier.height(10.dp))
                LabeledChoices("دُفع من", methods.map { it.name }, methodIndex.coerceIn(0, methods.lastIndex.coerceAtLeast(0))) { methodIndex = it }
                Spacer(Modifier.height(10.dp))
                QatTextField("وصف (اختياري)", description, { description = it }, placeholder = "مواصلات السوق")
                Spacer(Modifier.height(12.dp))
                PrimaryButton("حفظ المصروف", Modifier.fillMaxWidth(), enabled = value > 0) {
                    val category = categories.getOrNull(categoryIndex) ?: return@PrimaryButton
                    val method = methods.getOrNull(methodIndex) ?: return@PrimaryButton
                    scope.launch {
                        container.operations.recordExpense(
                            categoryId = category.id, amount = value, paymentMethodId = method.id,
                            description = description.ifBlank { null }
                        )
                        amount = ""; description = ""
                    }
                }
            }

            SectionHeader("مصاريف اليوم", "${rows.size}")
            if (rows.isEmpty()) EmptyState("لا مصاريف اليوم")
            rows.forEach { row ->
                LedgerRow(
                    title = row.categoryName,
                    subtitle = "${row.expense.description ?: "بدون وصف"} · ${row.methodName}",
                    value = Money.format(row.expense.amount),
                    valueColor = Color(0xFFD93036),
                    trailing = {
                        Text(
                            "إلغاء",
                            style = MaterialTheme.typography.labelSmall,
                            color = t.muted,
                            modifier = Modifier.clickableText { scope.launch { container.operations.voidExpense(row.expense.id) } }
                        )
                    },
                    showChevron = false
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** قابلية النقر على نص صغير (إلغاء) */
@Composable
private fun Modifier.clickableText(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
