package ye.qatledger.ui.screens.draws

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import ye.qatledger.core.util.Signature
import ye.qatledger.domain.model.*
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * سجل السحوبات:
 *  • كل سحب يُسجَّل فوراً بحالة «بانتظار التوقيع».
 *  • يصبح «مُعتمد» بعد التوقيع (بصمة SHA-256 + سجل تدقيق).
 *  • لا يُسمح بتجاوز المتاح (الرصيد − الأرباح غير المستحقة − السحوبات المعلّقة).
 *  • يمكن إرفاق صورة مستند لكل سحب، والإلغاء المنطقي يبقي الأثر.
 */
@Composable
fun DrawsScreen(
    container: AppContainer,
    openFormOnStart: Boolean = false,
    onQuickConsumed: () -> Unit = {}
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val draws by container.database.drawDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val people by container.partners.observeAllPeople().collectAsStateWithLifecycle(initialValue = emptyList())

    var showForm by remember { mutableStateOf(openFormOnStart) }
    var signTarget by remember { mutableStateOf<Long?>(null) }
    var drawingTarget by remember { mutableStateOf<Long?>(null) }
    var attachFor by remember { mutableStateOf<Long?>(null) }
    var voidTarget by remember { mutableStateOf<Long?>(null) }
    var signError by remember { mutableStateOf<String?>(null) }

    if (attachFor != null) {
        AttachmentsScreen(container, attachFor!!, onBack = { attachFor = null })
        return
    }

    val nameOf: (Long) -> String = { id -> people.firstOrNull { it.id == id }?.shortName ?: "شريك" }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("السحوبات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
                Text("يُقيَّد فوراً · يُعتمد بعد التوقيع", style = MaterialTheme.typography.bodySmall, color = t.muted)
            }
            PrimaryButton("سحب جديد", enabled = cards.isNotEmpty()) { showForm = true }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            cards.forEach { c ->
                StatCard(
                    c.partner.shortName, Money.compact(c.available),
                    modifier = Modifier.weight(1f), compact = true,
                    caption = if (c.unrealised > 0) "غير مستحق ${Money.compact(c.unrealised)}" else "متاح للسحب"
                )
            }
        }

        signError?.let { NoteBox(it, Color(0xFFD93036)) }

        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (draws.isEmpty()) {
                item { EmptyState("لا سحوبات بعد", "أول سحب سيظهر هنا فوراً «بانتظار التوقيع»") }
            }
            items(draws.size) { index ->
                val d = draws[index]
                val pending = d.status == DrawStatus.PENDING_SIGNATURE
                val voided = d.status == DrawStatus.VOID
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            nameOf(d.partnerId) + " · " + Money.format(d.amount) + " ر.ي",
                            style = MaterialTheme.typography.titleSmall, color = t.text,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            DateUtils.arabicFull(d.createdAt / 86_400_000L) + (d.note?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall, color = t.muted
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(
                                if (voided) "ملغى" else if (pending) "بانتظار التوقيع" else "مُعتمد",
                                if (voided) Color(0xFF8A8F98) else if (pending) Color(0xFFE0A526) else Color(0xFF2E9E63)
                            )
                            Text(
                                "📎 مستندات",
                                style = MaterialTheme.typography.labelSmall, color = t.primary,
                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                    .clickable { attachFor = d.id }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (pending && !voided) {
                        SecondaryButton("توقيع بخط اليد") { drawingTarget = d.id }
                    } else if (!voided) {
                        SecondaryButton("إلغاء") { voidTarget = d.id }
                    }
                }
            }
        }
    }

    if (showForm) {
        DrawFormScreen(container = container, cards = cards, onDismiss = { showForm = false })
    }
    drawingTarget?.let { id ->
        val draw = draws.firstOrNull { it.id == id }
        if (draw != null) {
            DrawSignaturePage(
                name = nameOf(draw.partnerId),
                amountText = Money.format(draw.amount) + " ر.ي",
                onBack = { drawingTarget = null },
                onSave = { encoded ->
                    scope.launch {
                        val hash = Signature.hash(
                            drawId = draw.id, partnerId = draw.partnerId,
                            amount = draw.amount, at = System.currentTimeMillis(),
                            previous = draw.referenceNo ?: ""
                        )
                        container.operations.signDraw(draw.id, ContractSignMethod.CONFIRM, hash, encoded)
                        drawingTarget = null
                    }
                }
            )
            return
        }
    }

    signTarget?.let { id ->
        val draw = draws.firstOrNull { it.id == id }
        if (draw != null) {
            SignatureDialog(
                title = "توقيع سحب",
                amount = draw.amount,
                onDismiss = { signTarget = null },
                onConfirm = { method ->
                    scope.launch {
                        val hash = Signature.hash(
                            drawId = draw.id,
                            partnerId = draw.partnerId,
                            amount = draw.amount,
                            at = System.currentTimeMillis(),
                            previous = draw.referenceNo ?: ""
                        )
                        val ok = container.operations.signDraw(draw.id, method, hash)
                        if (!ok) signError = "تعذّر توقيع السحب — قد يكون ملغى"
                        signTarget = null
                    }
                }
            )
        }
    }
    voidTarget?.let { id ->
        ConfirmDialog(
            title = "إلغاء السحب",
            message = "سيُعاد المبلغ لرصيد الشريك ويُسجَّل الإلغاء في سجل التدقيق. لا يُحذف السجل.",
            confirmText = "إلغاء السحب",
            destructive = true,
            onDismiss = { voidTarget = null },
            onConfirm = { scope.launch { container.operations.voidDraw(id); voidTarget = null } }
        )
    }
}

/** نموذج سحب جديد: يعرض الرصيد/غير المستحق/المعلّق/المتاح ويمنع التجاوز */
@Composable
private fun DrawFormScreen(
    container: AppContainer,
    cards: List<ye.qatledger.data.repository.PartnerCard>,
    onDismiss: () -> Unit
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    var selected by remember { mutableIntStateOf(0) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val card = cards.getOrNull(selected)
    val amount = amountText.toLongOrNull() ?: 0L
    val cashMethod = methods.firstOrNull { it.kind == PaymentKind.CASH } ?: methods.firstOrNull()

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        SubScreenHeader("سحب جديد", "يُسجَّل فوراً بانتظار التوقيع", onDismiss)
        Column(Modifier.padding(14.dp)) {
            LabeledChoices("الشريك", cards.map { it.partner.shortName }, selected) { selected = it }
            Spacer(Modifier.height(10.dp))
            if (card != null) {
                NoteBox(
                    "الرصيد ${Money.format(card.balance)} · غير مستحق ${Money.format(card.unrealised)} · " +
                        "معلّق ${Money.format(card.pendingDraws)} · المتاح ${Money.format(card.available)} ر.ي"
                )
            }
            Spacer(Modifier.height(10.dp))
            QatTextField("المبلغ (ر.ي)", amountText, { amountText = it.filter { c -> c.isDigit() } }, numeric = true)
            Spacer(Modifier.height(8.dp))
            QatTextField("السبب / الملاحظة", note, { note = it })
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("تسجيل السحب", Modifier.fillMaxWidth(), enabled = amount > 0 && cashMethod != null) {
                if (card == null || cashMethod == null) return@PrimaryButton
                if (amount > card.available) {
                    error = "المتاح ${Money.format(card.available)} ر.ي فقط — لا يمكن سحب أرباح غير مستحقة أو تجاوز المعلّق"
                    return@PrimaryButton
                }
                scope.launch {
                    val id = container.operations.recordDraw(
                        partnerId = card.partner.id,
                        amount = amount,
                        paymentMethodId = cashMethod.id,
                        note = note.ifBlank { null }
                    )
                    if (id > 0) onDismiss() else error = "تعذّر تسجيل السحب"
                }
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

/** صفحة بيضاء لتوقيع الشريك بخط يده على إيصال السحب */
@Composable
private fun DrawSignaturePage(
    name: String,
    amountText: String,
    onBack: () -> Unit,
    onSave: (String) -> Unit
) {
    var encoded by remember { mutableStateOf("") }
    var hasInk by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(18.dp)
    ) {
        Text(
            "إيصال سحب",
            color = Color(0xFF12263A),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
        )
        Text("الشريك: $name", color = Color(0xFF5A6A7A), style = MaterialTheme.typography.bodyMedium)
        Text("المبلغ: $amountText", color = Color(0xFF12263A), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "أقرّ باستلام المبلغ المذكور أعلاه.",
            color = Color(0xFF5A6A7A), style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(12.dp))
        SignaturePad(
            onStrokeCountChange = { hasInk = it > 0 },
            onEncodedChange = { encoded = it }
        )
        Spacer(Modifier.height(12.dp))
        Text("التاريخ: ${DateUtils.arabicFull(DateUtils.today())}", color = Color(0xFF5A6A7A), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.weight(1f))
        PrimaryButton("اعتماد السحب بالتوقيع", Modifier.fillMaxWidth(), enabled = hasInk) { onSave(encoded) }
        Spacer(Modifier.height(8.dp))
        SecondaryButton("رجوع", Modifier.fillMaxWidth(), onClick = onBack)
    }
}
