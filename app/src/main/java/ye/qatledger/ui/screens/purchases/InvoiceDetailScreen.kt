package ye.qatledger.ui.screens.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.ui.components.*
import ye.qatledger.ui.screens.draws.AttachmentsScreen
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * تفاصيل الفاتورة الإلكترونية (بدون طباعة): الرعوي، البنود، الإجمالي،
 * المدفوع/المتبقي، وروابط لملف الرعوي وللمديونية الناتجة.
 */
@Composable
fun InvoiceDetailScreen(container: AppContainer, id: Long, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val share = rememberShare()
    val row by container.ledger.observePurchase(id).collectAsStateWithLifecycle(initialValue = null)
    val lines by container.ledger.observePurchaseLines(id).collectAsStateWithLifecycle(initialValue = emptyList())

    val purchase = row?.purchase
    var showDocs by remember { mutableStateOf(false) }
    if (showDocs && purchase != null) {
        AttachmentsScreen(
            container = container,
            ownerId = purchase.id,
            onBack = { showDocs = false },
            owner = ye.qatledger.domain.model.AttachOwner.PURCHASE,
            title = "مستندات الفاتورة ${purchase.invoiceNo}"
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader(
            title = "فاتورة ${purchase?.invoiceNo ?: ""}",
            subtitle = purchase?.let { DateUtils.arabicFull(it.purchaseDate) },
            onBack = onBack
        )
        Column(Modifier.padding(14.dp)) {
            if (purchase == null) {
                EmptyState("الفاتورة غير موجودة أو ملغاة")
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("الإجمالي", Money.compact(purchase.totalAmount), modifier = Modifier.weight(1f))
                StatCard("عدد العلاقي", "${purchase.qalagiTotal}", modifier = Modifier.weight(1f), accent = t.secondary)
            }

            Spacer(Modifier.height(8.dp))
            SecondaryButton("📎 مستندات الفاتورة (صورة / إيصال)", Modifier.fillMaxWidth()) { showDocs = true }

            SectionHeader("بنود الفاتورة")
            lines.forEach { line ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.5f else 1f))
                        .padding(11.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(line.qatType, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${line.qalagiCount} علاقي × ${Money.format(line.unitPrice)}",
                            style = MaterialTheme.typography.labelSmall, color = t.muted
                        )
                    }
                    Text(Money.format(line.lineTotal), style = MaterialTheme.typography.titleSmall, color = t.primary, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f))
                    .padding(12.dp)
            ) {
                DetailRow("الرعوي", row?.supplierName ?: "—")
                DetailRow("المدفوع", Money.format(purchase.paidAmount) + " ر.ي")
                DetailRow("المتبقي", Money.format(row?.due ?: 0) + " ر.ي", emphasis = (row?.due ?: 0) > 0)
                DetailRow("الإجمالي", Money.format(purchase.totalAmount) + " ر.ي", emphasis = true)
                DetailRow("بالدولار", "≈ " + String.format("%.1f", purchase.totalAmount / 530.0) + " $")
            }

            if (!purchase.note.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                NoteBox(purchase.note ?: "")
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("مشاركة الفاتورة", Modifier.weight(1f)) {
                    val text = buildInvoiceText(purchase.invoiceNo, row?.supplierName ?: "", lines.map {
                        Triple(it.qatType, it.qalagiCount, it.unitPrice)
                    }, purchase.totalAmount, purchase.paidAmount, row?.due ?: 0)
                    share(text, "فاتورة ${purchase.invoiceNo}")
                }
                SecondaryButton("إلغاء الفاتورة", Modifier.weight(1f)) {
                    scope.launch {
                        container.operations.voidPurchase(purchase.id)
                        onBack()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            NoteBox("الإلغاء لا يحذف الفاتورة: يوسمها ملغاة، ويعيد أثرها المالي، ويُسجَّل في سجل التدقيق.")
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun buildInvoiceText(
    invoiceNo: String, supplier: String, lines: List<Triple<String, Int, Long>>,
    total: Long, paid: Long, due: Long
): String = buildString {
    appendLine("🧾 فاتورة قات #$invoiceNo")
    appendLine("الرعوي: $supplier")
    lines.forEach { appendLine("• ${it.first}: ${it.second} علاقي × ${Money.format(it.third)}") }
    appendLine("━━━━━━━━━━━")
    appendLine("الإجمالي: ${Money.format(total)} ر.ي")
    appendLine("المدفوع: ${Money.format(paid)} ر.ي")
    if (due > 0) appendLine("المتبقي: ${Money.format(due)} ر.ي")
}
