package ye.qatledger.ui.screens.purchases

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.domain.usecase.PurchaseLineInput
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * نموذج فاتورة الشراء:
 *  - رعوي (قائمة اختيار) + نوع القات + عدد العلاقي + سعر العلاقية
 *  - إجمالي تلقائي (عدد × سعر) بلا زر حساب
 *  - دفعة الآن أو كامل المبلغ، والباقي يصبح ديناً «علينا» تلقائياً
 *  - طريقة الدفع من المحافظ/الكاش
 * الأسطر المتعددة مدعومة (نوع قات مختلف في نفس الفاتورة).
 */
@Composable
fun PurchaseFormScreen(
    container: AppContainer,
    onDone: () -> Unit,
    onOpenInvoice: (Long) -> Unit
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val suppliers by container.database.supplierDao().observeActive().collectAsStateWithLifecycle(initialValue = emptyList())
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)

    var supplierIndex by remember { mutableIntStateOf(0) }
    var qatType by remember { mutableStateOf("برع") }
    var qalagi by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val count = Money.parseInput(qalagi) ?: 0
    val unit = Money.parseInput(price) ?: 0
    val total = count * unit
    val paidAmount = Money.parseInput(paid) ?: total

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader("فاتورة شراء قات", "الإجمالي يُحسب تلقائياً — ${DateUtils.todayLabel()}", onBack = onDone)
        Column(Modifier.padding(14.dp)) {

            if (suppliers.isEmpty()) {
                EmptyState("لا يوجد رعويون بعد", "أضف رعوياً أولاً من شاشة «الرعويون»")
                return@Column
            }

            LabeledChoices(
                label = "الرعوي / المورد",
                options = suppliers.map { it.name },
                selected = supplierIndex.coerceIn(0, suppliers.lastIndex),
                onSelect = { supplierIndex = it }
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QatTextField("نوع القات", qatType, { qatType = it }, Modifier.weight(1f), placeholder = "برع / قيفي / عنسي")
            }
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QatTextField(
                    "عدد العلاقي", qalagi, { qalagi = it.filter { c -> c.isDigit() } },
                    Modifier.weight(1f), numeric = true, placeholder = "0"
                )
                QatTextField(
                    "سعر العلاقية", price, { price = it.filter { c -> c.isDigit() } },
                    Modifier.weight(1f), numeric = true, placeholder = "0"
                )
            }

            Spacer(Modifier.height(12.dp))
            // الإجمالي التلقائي
            StatCard(
                label = "إجمالي الفاتورة (تلقائي)",
                value = Money.format(total) + " ر.ي",
                caption = if (total > 0) Money.dual(total, settings?.sarRate ?: 140, settings?.usdRate ?: 530) else "أدخل العدد والسعر",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            QatTextField(
                "المدفوع الآن", paid,
                { paid = it.filter { c -> c.isDigit() } },
                numeric = true,
                placeholder = if (total > 0) "اتركه فارغاً = دفع كامل ${Money.format(total)}" else "0",
                supporting = if (total > 0 && paidAmount < total) "المتبقي ${Money.format(total - paidAmount)} ر.ي → دين «علينا»" else null
            )

            Spacer(Modifier.height(10.dp))
            LabeledChoices(
                label = "طريقة الدفع",
                options = methods.map { it.name },
                selected = methodIndex.coerceIn(0, methods.lastIndex.coerceAtLeast(0)),
                onSelect = { methodIndex = it }
            )

            Spacer(Modifier.height(10.dp))
            QatTextField("ملاحظة (اختياري)", note, { note = it })

            error?.let {
                Spacer(Modifier.height(8.dp))
                NoteBox(it, tint = androidx.compose.ui.graphics.Color(0xFFD93036))
            }

            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (saving) "جارٍ الحفظ…" else "حفظ + إصدار فاتورة",
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving && count > 0 && unit > 0
            ) {
                error = null
                if (count <= 0 || unit <= 0) {
                    error = "عدد العلاقي وسعر العلاقية يجب أن يكونا أكبر من صفر"
                    return@PrimaryButton
                }
                saving = true
                scope.launch {
                    runCatching {
                        container.operations.recordPurchase(
                            supplierId = suppliers[supplierIndex].id,
                            lines = listOf(PurchaseLineInput(qatType.ifBlank { "قات" }, count.toInt(), unit)),
                            paidAmount = paidAmount.coerceIn(0, total),
                            paymentMethodId = methods.getOrNull(methodIndex)?.id,
                            note = note.ifBlank { null }
                        )
                    }.onSuccess { id -> onOpenInvoice(id) }
                        .onFailure { error = it.message ?: "تعذّر حفظ الفاتورة" }
                    saving = false
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** تاريخ اليوم بصيغة قصيرة للعرض في الترويسة */
private fun DateUtils.todayLabel(): String = arabicFull(today())
