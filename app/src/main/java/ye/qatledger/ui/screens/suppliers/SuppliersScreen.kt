package ye.qatledger.ui.screens.suppliers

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
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.repository.SupplierRow
import ye.qatledger.domain.calc.SupplierRating
import ye.qatledger.domain.model.SupplierType
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * الرعويون والموردون: قائمة بتقييم محسوب من الأداء + مستحقات كل واحد.
 * الضغط يفتح ملفه: فواتيره، مستحقاته، تواصل، وأزرار «شراء منه» و«تسديد».
 */
@Composable
fun SuppliersScreen(container: AppContainer) {
    val t = LocalThemeTokens.current
    val rows by container.ledger.observeSupplierRows().collectAsStateWithLifecycle(initialValue = emptyList())
    var showForm by remember { mutableStateOf(false) }
    var openId by remember { mutableStateOf<Long?>(null) }

    if (showForm) {
        SupplierFormScreen(container, onDone = { showForm = false })
        return
    }
    openId?.let { id ->
        SupplierDetailScreen(container, id, onBack = { openId = null })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("الرعويون والموردون", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("التقييم يُحسب من أداء المبيعات، وليس رأياً فقط", style = MaterialTheme.typography.bodySmall, color = t.muted)

        Spacer(Modifier.height(10.dp))
        PrimaryButton("＋ إضافة رعوي / مورد", Modifier.fillMaxWidth()) { showForm = true }

        SectionHeader("القائمة", "${rows.size} رعوي")
        if (rows.isEmpty()) {
            EmptyState("لا يوجد رعويون بعد", "أضف أول رعوي لتسجيل مشترياتك منه")
        }
        rows.forEach { row -> SupplierTile(row) { openId = row.supplier.id } }

        Spacer(Modifier.height(12.dp))
        NoteBox("التقييم: التصريف 45% · انتظام التوريد 25% · حجم البضاعة 20% · تقييمك اليدوي 10%.")
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SupplierTile(row: SupplierRow, onClick: () -> Unit) {
    val t = LocalThemeTokens.current
    val s = row.supplier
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
            AvatarCircle(s.name, "#0E7490")
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(
                        s.region,
                        if (s.supplierType == SupplierType.RAAWI) "رعوي" else "مورد",
                        s.qatTypes.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, color = t.muted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (row.due > 0) "علينا ${Money.compact(row.due)}" else "مسدّد",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.due > 0) t.secondary else androidx.compose.ui.graphics.Color(0xFF2E9E63),
                    fontWeight = FontWeight.Bold
                )
                Text(SupplierRating.starString(row.rating), style = MaterialTheme.typography.labelSmall, color = t.primary)
            }
        }
    }
}

@Composable
fun SupplierFormScreen(container: AppContainer, onDone: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var types by remember { mutableStateOf("") }
    var typeIndex by remember { mutableIntStateOf(0) }
    var rating by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader("إضافة رعوي / مورد", onBack = onDone)
        Column(Modifier.padding(14.dp)) {
            QatTextField("الاسم", name, { name = it }, placeholder = "أبو علي")
            Spacer(Modifier.height(10.dp))
            QatTextField("المنطقة", region, { region = it }, placeholder = "عمران")
            Spacer(Modifier.height(10.dp))
            QatTextField("الهاتف", phone, { phone = it }, numeric = true, placeholder = "777 000 111")
            Spacer(Modifier.height(10.dp))
            QatTextField("أنواع القات (فاصلة بينها)", types, { types = it }, placeholder = "برع، قيفي")
            Spacer(Modifier.height(10.dp))
            LabeledChoices("النوع", listOf("رعوي", "مورد"), typeIndex) { typeIndex = it }
            Spacer(Modifier.height(10.dp))
            LabeledChoices("تقييمك اليدوي (اختياري)", listOf("—", "★", "★★", "★★★", "★★★★", "★★★★★"), rating) { rating = it }
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, androidx.compose.ui.graphics.Color(0xFFD93036)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                if (name.isBlank()) { error = "الاسم مطلوب"; return@PrimaryButton }
                scope.launch {
                    container.database.supplierDao().insert(
                        ye.qatledger.data.local.entity.SupplierEntity(
                            name = name.trim(),
                            region = region.ifBlank { null },
                            phone = phone.ifBlank { null },
                            supplierType = if (typeIndex == 0) SupplierType.RAAWI else SupplierType.MOWARRID,
                            qatTypes = types.split(",", "،").map { it.trim() }.filter { it.isNotEmpty() },
                            ratingManual = rating.takeIf { it > 0 },
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    container.audit.log("supplier", null, ye.qatledger.domain.model.AuditAction.CREATE, after = "إضافة رعوي: ${name.trim()}")
                    onDone()
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun SupplierDetailScreen(container: AppContainer, id: Long, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val rows by container.ledger.observeSupplierRows().collectAsStateWithLifecycle(initialValue = emptyList())
    val purchases by container.database.purchaseDao().observeBySupplier(id).collectAsStateWithLifecycle(initialValue = emptyList())
    val row = rows.firstOrNull { it.supplier.id == id }
    var showPay by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader(row?.supplier?.name ?: "رعوي", row?.supplier?.region, onBack)
        Column(Modifier.padding(14.dp)) {
            if (row == null) { EmptyState("غير موجود"); return@Column }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("مستحق علينا", Money.compact(row.due), modifier = Modifier.weight(1f),
                    accent = if (row.due > 0) t.secondary else null)
                StatCard("فواتير", "${row.invoiceCount}", modifier = Modifier.weight(1f), caption = "${row.qalagiTotal} علاقي")
            }
            Spacer(Modifier.height(8.dp))
            StatCard("التقييم", SupplierRating.starString(row.rating),
                caption = if (row.supplier.ratingManual != null) "يدوي + محسوب" else "محسوب من الأداء",
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
            ) {
                DetailRow("الهاتف", row.supplier.phone ?: "—")
                DetailRow("أنواع القات", row.supplier.qatTypes.joinToString(" · ").ifBlank { "—" })
                DetailRow("إجمالي المشتريات", Money.format(row.purchasesTotal) + " ر.ي")
                DetailRow("آخر فاتورة", row.lastPurchaseDate?.let { DateUtils.full(it) } ?: "—")
            }
            if (row.due > 0) {
                Spacer(Modifier.height(10.dp))
                PrimaryButton("تسديد جزء من المستحق", Modifier.fillMaxWidth()) { showPay = true }
            }
            SectionHeader("فواتيره", "${purchases.size}")
            if (purchases.isEmpty()) EmptyState("لا فواتير بعد")
            purchases.forEach { p ->
                LedgerRow(
                    title = "فاتورة ${p.invoiceNo}",
                    subtitle = "${DateUtils.short(p.purchaseDate)} · ${p.qalagiTotal} علاقي",
                    value = Money.compact(p.totalAmount),
                    showChevron = false
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPay && row != null) {
        PayDebtDialog(container = container, supplierId = id, due = row.due, onDismiss = { showPay = false })
    }
}

/** تسديد مستحق مورد: يوزّع المبلغ على أقدم ديون «علينا» لهذا المورد */
@Composable
private fun PayDebtDialog(container: AppContainer, supplierId: Long, due: Long, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    var amount by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val value = Money.parseInput(amount) ?: 0

    Box(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Text("تسديد مستحق المورد", style = MaterialTheme.typography.titleLarge, color = t.text)
            Text("المتبقي ${Money.format(due)} ر.ي", style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(12.dp))
            QatTextField(
                "المبلغ", amount, { amount = it.filter { c -> c.isDigit() } },
                numeric = true, placeholder = "0",
                isError = value > due,
                supporting = if (value > due) "أكبر من المتبقي" else "يُوزَّع على أقدم الفواتير غير المسدّدة"
            )
            Spacer(Modifier.height(10.dp))
            LabeledChoices("طريقة الدفع", methods.map { it.name }, methodIndex) { methodIndex = it }
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, androidx.compose.ui.graphics.Color(0xFFD93036)) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("إلغاء", Modifier.weight(1f)) { onDismiss() }
                PrimaryButton("تسديد", Modifier.weight(1f), enabled = value > 0 && value <= due) {
                    val method = methods.getOrNull(methodIndex) ?: return@PrimaryButton
                    error = null
                    scope.launch {
                        val paid = container.operations.paySupplierDebts(supplierId, value, method.id)
                        if (paid > 0) onDismiss() else error = "لا توجد ديون مفتوحة لهذا المورد"
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
