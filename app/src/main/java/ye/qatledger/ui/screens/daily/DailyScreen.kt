package ye.qatledger.ui.screens.daily

import androidx.compose.foundation.background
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
import ye.qatledger.domain.model.StockDisposition
import ye.qatledger.domain.usecase.CloseDayUseCase
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * اليومية: كل أرقام اليوم في شاشة واحدة، ثم «إقفال اليوم».
 * الأرقام هنا من نفس محرّك الحساب (ProfitCalculator) المستخدم في الإقفال،
 * فلا يوجد فرق بين ما يُعرض وما يُقيَّد.
 */
@Composable
fun DailyScreen(
    container: AppContainer,
    openSalesOnStart: Boolean = false,
    onQuickConsumed: () -> Unit = {}
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val share = rememberShare()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val closure by container.database.closureDao().observeByDate(DateUtils.today())
        .collectAsStateWithLifecycle(initialValue = null)

    var remainingQalagi by remember { mutableStateOf("0") }
    var disposition by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<CloseDayUseCase.Preview?>(null) }
    var showSalesForm by remember { mutableStateOf(openSalesOnStart) }
    LaunchedEffect(openSalesOnStart) { if (openSalesOnStart) onQuickConsumed() }
    var confirming by remember { mutableStateOf(false) }
    var justClosed by remember { mutableStateOf<String?>(null) }
    val markets by container.database.marketDao().observeActive().collectAsStateWithLifecycle(initialValue = emptyList())
    var marketIndex by remember { mutableIntStateOf(0) }
    val selectedMarket = markets.getOrNull(marketIndex)

    val remaining = Money.parseInput(remainingQalagi)?.toInt() ?: 0
    val dispositionValue = if (disposition == 0) StockDisposition.LOSS else StockDisposition.CARRY

    // إعادة حساب المعاينة كلما تغيّر المتبقي أو نوع المعالجة
    LaunchedEffect(remaining, dispositionValue, selectedMarket?.id) {
        preview = container.closeDay.preview(
            DateUtils.today(), remaining, dispositionValue, selectedMarket?.id
        )
    }

    if (showSalesForm) {
        SalesFormScreen(container, onDone = { showSalesForm = false })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("اليومية", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
                Text(DateUtils.arabicFull(DateUtils.today()), style = MaterialTheme.typography.bodySmall, color = t.muted)
            }
            StatusBadge(
                if (closure != null) "مقفل ✓" else "مفتوح",
                if (closure != null) Color(0xFF2E9E63) else t.secondary
            )
        }

        val p = preview
        if (p == null) {
            Spacer(Modifier.height(20.dp))
            EmptyState("جارٍ حساب اليوم…")
            return@Column
        }

        // ── أرقام اليوم ──────────────────────────────────────
        SectionHeader("ملخص اليوم")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("المبيعات", Money.compact(p.salesTotal), modifier = Modifier.weight(1f),
                caption = "نقد ${Money.compact(p.cashSales)} · محافظ ${Money.compact(p.walletSales)}")
            StatCard("مشتريات القات", Money.compact(p.purchasesTotal), modifier = Modifier.weight(1f),
                accent = t.secondary, caption = "${p.qalagiPurchased} علاقي")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("المصاريف", Money.compact(p.expensesTotal), modifier = Modifier.weight(1f), accent = Color(0xFFD93036))
            StatCard("تكلفة البضاعة", Money.compact(p.result.cogs), modifier = Modifier.weight(1f), compact = true)
        }

        Spacer(Modifier.height(10.dp))
        SecondaryButton("＋ تسجيل مبيعات اليوم", Modifier.fillMaxWidth()) { showSalesForm = true }

        // ── القات المتبقي ────────────────────────────────────
        SectionHeader("القات المتبقي آخر اليوم", "الافتراضي: خسارة فورية")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
        ) {
            QatTextField(
                "عدد العلاقي المتبقي", remainingQalagi,
                { remainingQalagi = it.filter { c -> c.isDigit() } },
                numeric = true,
                supporting = if (p.unitCost > 0) "تكلفة العلاقية ${Money.format(p.unitCost)} · القيمة ${Money.format(p.remainingValue)}" else "لا مشتريات اليوم"
            )
            Spacer(Modifier.height(10.dp))
            LabeledChoices(
                "معالجة المتبقي",
                listOf("خسارة فورية (افتراضي)", "ترحيل لليوم التالي"),
                disposition
            ) { disposition = it }
            Spacer(Modifier.height(6.dp))
            Text(
                if (dispositionValue == StockDisposition.LOSS)
                    "يُحتسب كخسارة داخل تكلفة اليوم (المشتريات لا تُطرح منها قيمته)."
                else
                    "يبقى أصلاً في المخزون ويُضاف إلى تكلفة الغد — الربح اليوم أعلى لكن الغد يتحمّلها.",
                style = MaterialTheme.typography.labelSmall, color = t.muted
            )
        }

        // ── الحساب ───────────────────────────────────────────
        SectionHeader("الحساب قبل الإقفال")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
        ) {
            DetailRow("المبيعات", Money.format(p.salesTotal) + " ر.ي")
            DetailRow("− تكلفة البضاعة المباعة", Money.format(p.result.cogs) + " ر.ي")
            DetailRow("− المصاريف التشغيلية", Money.format(p.expensesTotal) + " ر.ي")
            Hairline()
            DetailRow("الربح التشغيلي", Money.format(p.result.operatingProfit) + " ر.ي", emphasis = true)
            DetailRow("− احتياط اليوم", Money.format(p.result.reserveTopup) + " ر.ي")
            DetailRow(
                "الصافي الموزَّع", Money.format(p.result.netProfit) + " ر.ي",
                emphasis = true, valueColor = if (p.result.netProfit >= 0) Color(0xFF2E9E63) else Color(0xFFD93036)
            )
            Hairline()
            DetailRow("نصيب كل شريك", Money.format(p.result.perPartnerShare) + " ر.ي")
            if (p.result.remainder != 0L) DetailRow("باقي القسمة (للأول)", Money.format(p.result.remainder) + " ر.ي")
            if (p.carriedFromPrevious > 0) DetailRow("مخزون مُرحَّل من الأمس", Money.format(p.carriedFromPrevious) + " ر.ي")
        }

        // ── السوق + الإقفال ─────────────────────────────────
        Spacer(Modifier.height(14.dp))
        if (closure == null && markets.isNotEmpty()) {
            SectionHeader("سوق اليوم", "يمكنك تغييره كل يوم")
            LabeledChoices(
                "أين عملتم اليوم؟",
                markets.map { it.name } + listOf("بدون سوق"),
                marketIndex.coerceIn(0, markets.size),
                onSelect = { idx -> marketIndex = idx }
            )
            Spacer(Modifier.height(6.dp))
        }
        if (closure == null) {
            PrimaryButton(
                text = if (confirming) "تأكيد الإقفال النهائي" else "إقفال اليوم",
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!confirming) { confirming = true; return@PrimaryButton }
                scope.launch {
                    val snapshotPreview = container.closeDay.preview(
                        DateUtils.today(), remaining, dispositionValue,
                        markets.getOrNull(marketIndex)?.id
                    )
                    val id = container.closeDay.close(snapshotPreview)
                    confirming = false
                    if (id != null) {
                        justClosed = snapshotPreview.let { prev ->
                            container.closeDay.buildSnapshot(
                                prev, (settings?.reserveBalance ?: 0) + prev.result.reserveTopup,
                                prev.result.shares(), container.database.partnerDao().getPartners()
                            )
                        }
                    }
                }
            }
            if (confirming) {
                Spacer(Modifier.height(6.dp))
                NoteBox("الإقفال نهائي لهذا اليوم: لا يمكن تعديل حركاته بعد الآن. راجع الأرقام أعلاه أولاً.", t.secondary)
                Spacer(Modifier.height(4.dp))
                SecondaryButton("رجوع للمراجعة", Modifier.fillMaxWidth()) { confirming = false }
            }
        } else {
            NoteBox("تم إقفال هذا اليوم. الأرباح قُيِّدت في حسابات الشركاء، والاحتياط حُدِّث.", Color(0xFF2E9E63))
            Spacer(Modifier.height(8.dp))
            val snap = justClosed ?: closure?.reportSnapshot.orEmpty()
            PrimaryButton("مشاركة تقرير اليوم", Modifier.fillMaxWidth()) { share(snap, "تقرير يوم ${DateUtils.full(DateUtils.today())}") }
        }

        justClosed?.let {
            Spacer(Modifier.height(14.dp))
            SectionHeader("تقرير الإقفال")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.5f else 1f)).padding(12.dp)
            ) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = t.text)
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

/** نموذج إدخال مبيعات اليوم (إجمالي مجمّع كما اخترت) */
@Composable
fun SalesFormScreen(container: AppContainer, onDone: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    val todaySales by container.ledger.observeSales(DateUtils.today()).collectAsStateWithLifecycle(initialValue = emptyList())
    var amount by remember { mutableStateOf("") }
    var qalagi by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val value = Money.parseInput(amount) ?: 0

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader("تسجيل مبيعات", "إجمالي مجمّع — يمكنك التسجيل أكثر من مرة", onBack = onDone)
        Column(Modifier.padding(14.dp)) {
            QatTextField("مبلغ البيع", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0")
            Spacer(Modifier.height(10.dp))
            QatTextField("عدد العلاقي المباع (اختياري)", qalagi, { qalagi = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0")
            Spacer(Modifier.height(10.dp))
            LabeledChoices("طريقة القبض", methods.map { it.name }, methodIndex) { methodIndex = it }
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("حفظ البيع", Modifier.fillMaxWidth(), enabled = value > 0) {
                val method = methods.getOrNull(methodIndex)
                if (method == null) { error = "لا توجد طريقة دفع"; return@PrimaryButton }
                scope.launch {
                    container.operations.recordSale(
                        amount = value, paymentMethodId = method.id,
                        qalagiCount = Money.parseInput(qalagi)?.toInt() ?: 0
                    )
                    onDone()
                }
            }

            SectionHeader("مبيعات مسجّلة اليوم", "${todaySales.size}")
            if (todaySales.isEmpty()) EmptyState("لا مبيعات مسجّلة بعد")
            val methodNames = methods.associate { it.id to it.name }
            todaySales.forEach { s ->
                LedgerRow(
                    title = Money.format(s.amount) + " ر.ي",
                    subtitle = "${methodNames[s.paymentMethodId] ?: "—"}${if (s.qalagiCount > 0) " · ${s.qalagiCount} علاقي" else ""}",
                    value = if (s.isCredit) "آجل" else "نقد",
                    showChevron = false
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
