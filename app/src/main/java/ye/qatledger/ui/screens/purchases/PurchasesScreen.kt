package ye.qatledger.ui.screens.purchases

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.repository.PurchaseRow
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens
import ye.qatledger.ui.theme.LocalThemeTokens as T

/**
 * المشتريات: كل فواتير القات. الضغط على الفاتورة يفتح تفاصيلها.
 * زر «شراء جديد» يفتح النموذج (رعوي + نوع القات + عدد العلاقي + السعر + الإجمالي تلقائي).
 */
@Composable
fun PurchasesScreen(
    container: AppContainer,
    openFormOnStart: Boolean = false,
    onQuickConsumed: () -> Unit = {}
) {
    val rows by container.ledger.observePurchaseRows().collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val t = LocalThemeTokens.current
    var showForm by remember { mutableStateOf(openFormOnStart) }
    LaunchedEffect(openFormOnStart) { if (openFormOnStart) onQuickConsumed() }
    var openInvoice by remember { mutableStateOf<Long?>(null) }
    var showAll by remember { mutableStateOf(false) }

    if (showForm) {
        PurchaseFormScreen(
            container = container,
            onDone = { showForm = false },
            onOpenInvoice = { id -> showForm = false; openInvoice = id }
        )
        return
    }
    openInvoice?.let { id ->
        InvoiceDetailScreen(container = container, id = id, onBack = { openInvoice = null })
        return
    }

    val visible = if (showAll) rows else rows.filter { it.purchase.purchaseDate == DateUtils.today() }
    val total = visible.sumOf { it.purchase.totalAmount }
    val qalagi = visible.sumOf { it.purchase.qalagiTotal }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("المشتريات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
                Text("فواتير القات اليوم · ${DateUtils.arabicFull(DateUtils.today())}", style = MaterialTheme.typography.bodySmall, color = t.muted)
            }
            StatusBadge("$qalagi علاقي", t.secondary)
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("إجمالي الفواتير", Money.compact(total), modifier = Modifier.weight(1f), caption = "${visible.size} فاتورة")
            StatCard(
                "بالريال السعودي", Money.format(total / (settings?.sarRate ?: 140L).coerceAtLeast(1L)) + " ر.س",
                modifier = Modifier.weight(1f), accent = t.secondary, compact = true
            )
        }

        Spacer(Modifier.height(10.dp))
        PrimaryButton(text = "＋ فاتورة شراء جديدة", modifier = Modifier.fillMaxWidth()) { showForm = true }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SecondaryButton(
                text = if (showAll) "اليوم فقط" else "كل الفواتير",
                modifier = Modifier.width(130.dp)
            ) { showAll = !showAll }
        }
        SectionHeader(if (showAll) "كل فواتير القات" else "فواتير اليوم")

        if (visible.isEmpty()) {
            EmptyState("لا فواتير في هذه الفترة", "سجّل أول فاتورة شراء لتبدأ اليومية")
        }
        visible.forEach { row -> PurchaseTile(row) { openInvoice = row.purchase.id } }

        Spacer(Modifier.height(14.dp))
        NoteBox("الفاتورة تخص القات فقط. المصاريف التشغيلية سجل منفصل لكنها تُخصم من ربح نفس اليوم في اليومية.")
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PurchaseTile(row: PurchaseRow, onClick: () -> Unit) {
    val t = LocalThemeTokens.current
    val p = row.purchase
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f))
            .clickable { onClick() }
            .padding(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(row.supplierName, t.primary.value.toLong().toString())
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(row.supplierName, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
                Text(
                    "فاتورة ${p.invoiceNo} · ${DateUtils.short(p.purchaseDate)}",
                    style = MaterialTheme.typography.labelSmall, color = t.muted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(p.totalAmount), style = MaterialTheme.typography.titleSmall, color = t.primary, fontWeight = FontWeight.Bold)
                Text("${p.qalagiTotal} علاقي", style = MaterialTheme.typography.labelSmall, color = t.muted)
            }
        }
        if (row.due > 0) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge("متبقٍ ${Money.format(row.due)} ر.ي", t.secondary)
            }
        }
    }
}
