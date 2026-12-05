package ye.qatledger.ui.screens.partners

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
import ye.qatledger.data.repository.PartnerCard
import ye.qatledger.domain.calc.Vesting
import ye.qatledger.domain.model.EquityEntryType
import ye.qatledger.domain.model.Labels
import ye.qatledger.domain.model.PartnerRole
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * ملف الشريك: كل شيء عنه في مكان واحد.
 * رأس المال · الأرباح · المسحوبات · الرصيد · سجل الحركات · سحوباته.
 * أزرار: «سحب»، «تبرع لرأس المال»، «إضافة رأس مال».
 */
@Composable
fun PartnerDetailScreen(container: AppContainer, partnerId: Long, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val people by container.partners.observeAllPeople().collectAsStateWithLifecycle(initialValue = emptyList())
    val entries by container.partners.observeEquity(partnerId).collectAsStateWithLifecycle(initialValue = emptyList())
    val draws by container.partners.observeDraws(partnerId).collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    var showDraw by remember { mutableStateOf(false) }
    var showDonate by remember { mutableStateOf(false) }
    var showCapital by remember { mutableStateOf(false) }
    var showPenalty by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showRoles by remember { mutableStateOf(false) }
    var showContribs by remember { mutableStateOf(false) }

    val card = cards.firstOrNull { it.partner.id == partnerId }
    val person = people.firstOrNull { it.id == partnerId }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
    ) {
        SubScreenHeader(
            person?.fullName ?: "شريك",
            if (person?.role == PartnerRole.ACCOUNTANT) "المحاسب — مستخدم التطبيق" else "شريك في رأس المال",
            onBack
        )
        Column(Modifier.padding(14.dp)) {
            if (card == null || person == null) { EmptyState("الشريك غير موجود"); return@Column }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("رأس المال", Money.compact(card.capital), modifier = Modifier.weight(1f))
                StatCard("الأرباح", Money.compact(card.profit), modifier = Modifier.weight(1f), accent = Color(0xFF2E9E63))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("المسحوبات", Money.compact(card.drawn), modifier = Modifier.weight(1f), accent = Color(0xFFD93036))
                StatCard("المتاح للسحب", Money.compact(card.available), modifier = Modifier.weight(1f), caption = "بعد الاستحقاق والمعلّق")
            }

            if (card.unrealised != 0L) {
                Spacer(Modifier.height(8.dp))
                NoteBox(
                    "أرباح ${Money.format(card.unrealised)} ر.ي من هذه الفترة لم تُستحق بعد. " +
                        "تُستحق في ${DateUtils.full(Vesting.vestingDate(DateUtils.today(), settings?.profitPeriod ?: ye.qatledger.domain.model.ProfitPeriod.DAILY))} " +
                        "(فترة ${Labels.profitPeriod[settings?.profitPeriod] ?: "يومي"})."
                )
            }

            SecondaryButton("✏️ تعديل بيانات الشريك", Modifier.fillMaxWidth()) { showEdit = true }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("🧩 أدواره", Modifier.weight(1f)) { showRoles = true }
                SecondaryButton("🎁 ما قدّمه", Modifier.weight(1f)) { showContribs = true }
            }
            SectionHeader("بيانات التواصل والمحافظ")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
            ) {
                DetailRow("الاسم الكامل", person.fullName)
                DetailRow("الهاتف", person.phone ?: "—")
                DetailRow("نسبة المساهمة", String.format("%.2f", person.shareWeight / 3.0 * 100) + "%")
                DetailRow("أرقام المحافظ", person.walletNumbers.joinToString(" · ").ifBlank { "—" })
                DetailRow("الرصيد الحالي", Money.format(card.balance) + " ر.ي", emphasis = true)
                DetailRow("سحوبات معلّقة", Money.format(card.pendingDraws) + " ر.ي")
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("سحب", Modifier.weight(1f)) { showDraw = true }
                SecondaryButton("تبرع لرأس المال", Modifier.weight(1f)) { showDonate = true }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("＋ إضافة رأس مال", Modifier.fillMaxWidth()) { showCapital = true }

            SectionHeader("سحوباته", "${draws.size}")
            if (draws.isEmpty()) EmptyState("لا سحوبات")
            draws.forEach { d ->
                LedgerRow(
                    title = Money.format(d.amount) + " ر.ي",
                    subtitle = "${DateUtils.full(java.time.Instant.ofEpochMilli(d.requestedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay())} · ${d.note ?: "بدون ملاحظة"}",
                    value = Labels.drawStatus[d.status] ?: "",
                    valueColor = if (d.status == ye.qatledger.domain.model.DrawStatus.APPROVED) Color(0xFF2E9E63) else t.secondary,
                    showChevron = false
                )
            }

            SectionHeader("سجل الحركات", "${entries.size}")
            if (entries.isEmpty()) EmptyState("لا حركات")
            entries.take(40).forEach { e ->
                LedgerRow(
                    title = Labels.equityType[e.entryType] ?: e.entryType.name,
                    subtitle = DateUtils.full(e.entryDate) + (e.note?.let { " · $it" } ?: ""),
                    value = (if (e.amountSigned > 0) "+" else "") + Money.format(e.amountSigned),
                    valueColor = if (e.amountSigned >= 0) Color(0xFF2E9E63) else Color(0xFFD93036),
                    showChevron = false
                )
            }
            // ── بند الانسحاب ─────────────────────────────────────
            SectionHeader("بند الانسحاب", "50% من رأس المال")
            var exit by remember { mutableStateOf<ye.qatledger.domain.calc.ExitSettlement.Result?>(null) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
            ) {
                if (exit == null) {
                    Text(
                        "لو طلب الشريك الانسحاب اليوم: تُحسب التسوية فوراً وفق السيولة والالتزامات.",
                        style = MaterialTheme.typography.bodySmall, color = t.muted
                    )
                } else {
                    val r = exit!!
                    DetailRow("الاستحقاق (50% من رأس المال)", Money.format(r.entitlement) + " ر.ي", emphasis = true)
                    DetailRow("القرار", if (r.canPay) "يمكن الصرف الآن" else "لا يمكن الصرف الآن",
                        valueColor = if (r.canPay) Color(0xFF2E9E63) else Color(0xFFD93036))
                    DetailRow("الرصيد بعد الصرف", Money.format(r.remainingAfterPay) + " ر.ي")
                    Spacer(Modifier.height(6.dp))
                    Text(r.reason, style = MaterialTheme.typography.labelMedium, color = t.muted)
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton("احسب تسوية الانسحاب", Modifier.fillMaxWidth()) {
                    scope.launch { exit = container.operations.evaluateExit(partnerId) }
                }
            }
            Spacer(Modifier.height(8.dp))
            NoteBox("المطالبة الكاملة أثناء انهيار المشروع تُعتبر إخلالاً بالأمانة (بند العقد) وتُصادر الأرباح غير المستحقة. القرار بيد المحاسب وحده في وضع الأزمة.")

            // ── خيانة الأمانة (زر محمي بتأكيد + سبب) ──────────────
            SectionHeader("إجراء استثنائي", "بتأكيد مزدوج")
            SecondaryButton("⚠️ مصادرة الأرباح المتراكمة (خيانة أمانة)", Modifier.fillMaxWidth()) {
                showPenalty = true
            }
            Spacer(Modifier.height(6.dp))
            NoteBox("يُصادر الأرباح المتراكمة غير المستحقة فقط ويوزّعها بالتساوي على باقي الشركاء، ولا يمسّ رأس المال. يُسجَّل السبب وكل قيد في سجل التدقيق.")

            Spacer(Modifier.height(16.dp))
            NoteBox("التبرع برأس المال قرار فردي لا يحتاج موافقة: ينقل المبلغ من أرباحك إلى رأس مالك في الشركة.")
            Spacer(Modifier.height(16.dp))
        }
    }

    // نستخدم متغيراً غير قابل للعدم بعد التحقق أعلاه
    val safeCard = card
    if (safeCard != null) {
        if (showDonate) DonateDialog(container, safeCard, onDismiss = { showDonate = false })
        if (showCapital) AddCapitalDialog(container, safeCard, onDismiss = { showCapital = false })
        if (showDraw) QuickDrawDialog(container, safeCard, onDismiss = { showDraw = false })
        if (showPenalty) PenaltyDialog(container, safeCard, onDismiss = { showPenalty = false })
        if (showEdit) PartnerProfileEditDialog(container, safeCard, onDismiss = { showEdit = false })
        if (showRoles) PartnerRolesScreen(
            container, safeCard.partner.id, safeCard.partner.shortName,
            onBack = { showRoles = false }
        )
        if (showContribs) ContributionsScreen(
            container, partnerId = safeCard.partner.id, partnerName = safeCard.partner.shortName,
            onBack = { showContribs = false }
        )
    }
}

/** سحب سريع من ملف الشريك (نفس محرّك السحب في تبويب السحوبات) */
@Composable
private fun QuickDrawDialog(container: AppContainer, card: PartnerCard, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    var amount by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val value = Money.parseInput(amount) ?: 0

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample).clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp)
        ) {
            Text("سحب لـ ${card.partner.shortName}", style = MaterialTheme.typography.titleLarge, color = t.text, fontWeight = FontWeight.Bold)
            Text("المتاح ${Money.format(card.available)} ر.ي · يُسجَّل بحالة بانتظار التوقيع", style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(12.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0")
            Spacer(Modifier.height(10.dp))
            LabeledChoices("طريقة الصرف", methods.map { it.name }, methodIndex) { methodIndex = it }
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("تسجيل السحب", Modifier.fillMaxWidth(), enabled = value > 0) {
                val method = methods.getOrNull(methodIndex) ?: return@PrimaryButton
                scope.launch {
                    container.operations.recordDraw(card.partner.id, value, method.id)
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth()) { onDismiss() }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DonateDialog(container: AppContainer, card: PartnerCard, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val value = Money.parseInput(amount) ?: 0

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample).clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp)
        ) {
            Text("تبرع لرأس المال", style = MaterialTheme.typography.titleLarge, color = t.text, fontWeight = FontWeight.Bold)
            Text("${card.partner.shortName} · أرباحك ${Money.format(card.profit)} ر.ي", style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(12.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0",
                isError = value > card.available, supporting = "من الأرباح المتاحة ${Money.format(card.available)} ر.ي")
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("تأكيد التبرع", Modifier.fillMaxWidth(), enabled = value > 0 && value <= card.available) {
                scope.launch {
                    val ok = container.operations.donateToCapital(card.partner.id, value, "تبرع لرأس المال")
                    if (ok) onDismiss() else error = "تعذّر التسجيل"
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth()) { onDismiss() }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AddCapitalDialog(container: AppContainer, card: PartnerCard, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val value = Money.parseInput(amount) ?: 0

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample).clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp)
        ) {
            Text("إضافة رأس مال", style = MaterialTheme.typography.titleLarge, color = t.text, fontWeight = FontWeight.Bold)
            Text("يُسجَّل باسم ${card.partner.shortName} في دفتر الحقوق", style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(12.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true)
            Spacer(Modifier.height(10.dp))
            QatTextField("ملاحظة", note, { note = it })
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = value > 0) {
                scope.launch {
                    container.operations.addCapital(
                        card.partner.id, value,
                        ye.qatledger.domain.model.ContributionSource.EXTRA,
                        note.ifBlank { null }
                    )
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth()) { onDismiss() }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** حوار مصادرة الأرباح — تأكيد مزدوج + سبب إلزامي (A10) */
@Composable
private fun PenaltyDialog(
    container: AppContainer,
    card: PartnerCard,
    onDismiss: () -> Unit
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text("مصادرة الأرباح المتراكمة", style = MaterialTheme.typography.titleMedium, color = Color(0xFFD93036), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "الشريك: ${card.partner.fullName} · الأرباح الحالية ${Money.format(card.profit)} ر.ي",
                style = MaterialTheme.typography.bodySmall, color = t.muted
            )
            Spacer(Modifier.height(8.dp))
            result?.let { NoteBox(it, Color(0xFF2E9E63)); return@Dialog }
            QatTextField("سبب القرار (إلزامي — يُحفظ في التدقيق)", reason, { reason = it })
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                if (confirmed) "✓ تم التأكيد — اضغط الزر أدناه" else "تأكيد أول: أفهم أن هذا لا يُلغى",
                Modifier.fillMaxWidth(),
                enabled = !confirmed
            ) { confirmed = true }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "تنفيذ المصادرة",
                Modifier.fillMaxWidth(),
                enabled = confirmed && reason.isNotBlank()
            ) {
                scope.launch {
                    val amount = container.operations.applyBetrayalPenalty(card.partner.id, reason)
                    result = if (amount > 0)
                        "تمت مصادرة ${Money.format(amount)} ر.ي وتوزيعها على باقي الشركاء."
                    else "لا توجد أرباح متراكمة للمصادرة"
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("رجوع", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
