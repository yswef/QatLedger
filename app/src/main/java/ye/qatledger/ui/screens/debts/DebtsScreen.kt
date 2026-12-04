package ye.qatledger.ui.screens.debts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.local.entity.DebtEntity
import ye.qatledger.domain.model.DebtDirection
import ye.qatledger.domain.model.DebtStatus
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * المديونيات — واجهتان منفصلتان تماماً: «لنا» و«علينا».
 * كل واجهة لها إجماليها وقائمتها، والسداد يخصم من الإجمالي فوراً.
 */
@Composable
fun DebtsScreen(container: AppContainer) {
    val t = LocalThemeTokens.current
    var tab by remember { mutableIntStateOf(0) }
    val direction = if (tab == 0) DebtDirection.RECEIVABLE else DebtDirection.PAYABLE
    val rows by container.ledger.observeDebtRows(direction).collectAsStateWithLifecycle(initialValue = emptyList())
    val receivables by container.database.debtDao().observeOutstanding(DebtDirection.RECEIVABLE).collectAsStateWithLifecycle(initialValue = 0L)
    val payables by container.database.debtDao().observeOutstanding(DebtDirection.PAYABLE).collectAsStateWithLifecycle(initialValue = 0L)
    var showForm by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<DebtEntity?>(null) }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("المديونيات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("واجهتان منفصلتان — لا تختلطان", style = MaterialTheme.typography.bodySmall, color = t.muted)

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("لنا", Money.compact(receivables), modifier = Modifier.weight(1f), accent = Color(0xFF2E9E63))
            StatCard("علينا", Money.compact(payables), modifier = Modifier.weight(1f), accent = Color(0xFFD93036))
        }

        Spacer(Modifier.height(12.dp))
        LabeledChoices("الواجهة", listOf("لنا — ديون على الغير", "علينا — ديون للموردين"), tab) { tab = it }

        Spacer(Modifier.height(10.dp))
        PrimaryButton("＋ إضافة دين", Modifier.fillMaxWidth()) { showForm = true }

        SectionHeader(if (tab == 0) "ديون لنا" else "ديون علينا", "${rows.count { it.remaining > 0 }} مفتوحة")
        val open = rows.filter { it.remaining > 0 }
        if (open.isEmpty()) EmptyState(if (tab == 0) "لا ديون لنا" else "لا ديون علينا", "الديون تُنشأ تلقائياً من الفواتير الآجلة أيضاً")
        open.forEach { row ->
            Column(
                Modifier.fillMaxWidth().padding(bottom = 7.dp)
                    .clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f))
                    .clickable { payTarget = row.debt }.padding(11.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.debt.counterpartyName, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(
                                row.debt.dueDate?.let { "استحقاق ${DateUtils.short(it)}" },
                                when (row.debt.status) {
                                    DebtStatus.PARTIAL -> "سداد جزئي"
                                    DebtStatus.OPEN -> "غير مسدَّد"
                                    else -> null
                                },
                                row.debt.note
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall, color = t.muted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.format(row.remaining), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            color = if (tab == 0) Color(0xFF2E9E63) else Color(0xFFD93036))
                        Text("اضغط للسداد", style = MaterialTheme.typography.labelSmall, color = t.muted)
                    }
                }
                if (row.debt.paidAmount > 0) {
                    Spacer(Modifier.height(5.dp))
                    Text("مسدَّد ${Money.format(row.debt.paidAmount)} من ${Money.format(row.debt.amount)}",
                        style = MaterialTheme.typography.labelSmall, color = t.muted)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showForm) {
        DebtFormScreen(container, direction, onDone = { showForm = false })
    }
    payTarget?.let { debt ->
        PayDialog(container, debt, onDismiss = { payTarget = null })
    }
}

@Composable
private fun DebtFormScreen(container: AppContainer, direction: DebtDirection, onDone: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueIn by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val value = Money.parseInput(amount) ?: 0

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("دين ${if (direction == DebtDirection.RECEIVABLE) "لنا" else "علينا"}", onBack = onDone)
        Column(Modifier.padding(14.dp)) {
            QatTextField("الطرف الآخر", name, { name = it }, placeholder = "محل النصر / أبو علي")
            Spacer(Modifier.height(10.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0")
            Spacer(Modifier.height(10.dp))
            QatTextField("الاستحقاق بعد كم يوم (اختياري)", dueIn, { dueIn = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "12")
            Spacer(Modifier.height(10.dp))
            QatTextField("ملاحظة", note, { note = it })
            Spacer(Modifier.height(14.dp))
            PrimaryButton("حفظ الدين", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && value > 0) {
                scope.launch {
                    val due = Money.parseInput(dueIn)?.let { DateUtils.today() + it }
                    container.database.debtDao().insert(
                        DebtEntity(
                            direction = direction, counterpartyName = name.trim(), amount = value,
                            dueDate = due, status = DebtStatus.OPEN,
                            origin = ye.qatledger.domain.model.DebtOrigin.MANUAL,
                            note = note.ifBlank { null },
                            createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
                        )
                    )
                    container.audit.log("debt", null, ye.qatledger.domain.model.AuditAction.CREATE,
                        after = "دين ${if (direction == DebtDirection.RECEIVABLE) "لنا" else "علينا"} $value ر.ي — ${name.trim()}")
                    onDone()
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PayDialog(container: AppContainer, debt: DebtEntity, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    val remaining = debt.amount - debt.paidAmount
    var amount by remember { mutableStateOf(remaining.toString()) }
    var methodIndex by remember { mutableIntStateOf(0) }
    val value = Money.parseInput(amount) ?: 0

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample).clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp)
        ) {
            Text("سداد: ${debt.counterpartyName}", style = MaterialTheme.typography.titleLarge, color = t.text)
            Text("المتبقي ${Money.format(remaining)} ر.ي", style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(12.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true,
                isError = value > remaining, supporting = if (value > remaining) "أكبر من المتبقي" else null)
            Spacer(Modifier.height(10.dp))
            LabeledChoices("طريقة السداد", methods.map { it.name }, methodIndex) { methodIndex = it }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("إلغاء", Modifier.weight(1f)) { onDismiss() }
                PrimaryButton("تأكيد", Modifier.weight(1f), enabled = value > 0 && value <= remaining) {
                    val method = methods.getOrNull(methodIndex) ?: return@PrimaryButton
                    scope.launch {
                        container.operations.payDebt(debt.id, value, method.id)
                        onDismiss()
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
