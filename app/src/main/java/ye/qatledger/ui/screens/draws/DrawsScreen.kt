package ye.qatledger.ui.screens.draws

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
import ye.qatledger.data.repository.DrawRow
import ye.qatledger.domain.model.DrawStatus
import ye.qatledger.domain.model.DrawType
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * السحوبات: سجل مالي كامل بحالتين (بانتظار التوقيع / مُعتمد).
 * • المحاسب يسجّل السحب فوراً — لا ينتظر موافقة أحد.
 * • الشريك يوقّع لاحقاً عند توفره، فيُصبح «مُعتمد».
 * • المرفق (صورة مستند) اختياري.
 */
@Composable
fun DrawsScreen(container: AppContainer) {
    val t = LocalThemeTokens.current
    val rows by container.ledger.observeDrawRows().collectAsStateWithLifecycle(initialValue = emptyList())
    var showForm by remember { mutableStateOf(false) }
    var signRow by remember { mutableStateOf<DrawRow?>(null) }
    var filter by remember { mutableIntStateOf(0) }

    if (showForm) {
        DrawFormScreen(container, onDone = { showForm = false })
        return
    }

    val filtered = when (filter) {
        0 -> rows
        1 -> rows.filter { it.draw.status == DrawStatus.PENDING_SIGNATURE }
        else -> rows.filter { it.draw.status == DrawStatus.APPROVED }
    }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("السحوبات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("كل سحب يُسجَّل فوراً بحالة «بانتظار التوقيع»", style = MaterialTheme.typography.bodySmall, color = t.muted)

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("بانتظار التوقيع",
                Money.compact(rows.filter { it.draw.status == DrawStatus.PENDING_SIGNATURE }.sumOf { it.draw.amount }),
                modifier = Modifier.weight(1f), accent = t.secondary,
                caption = "${rows.count { it.draw.status == DrawStatus.PENDING_SIGNATURE }} سحب")
            StatCard("مُعتمد", Money.compact(rows.filter { it.draw.status == DrawStatus.APPROVED }.sumOf { it.draw.amount }),
                modifier = Modifier.weight(1f), caption = "${rows.count { it.draw.status == DrawStatus.APPROVED }} سحب")
        }

        Spacer(Modifier.height(12.dp))
        PrimaryButton("＋ سحب جديد", Modifier.fillMaxWidth()) { showForm = true }
        Spacer(Modifier.height(8.dp))
        LabeledChoices("تصفية", listOf("الكل", "بانتظار التوقيع", "مُعتمد"), filter) { filter = it }

        SectionHeader("السجل", "${filtered.size}")
        if (filtered.isEmpty()) EmptyState("لا سحوبات", "التوقيع داخل التطبيق معتمد بالتراضي حسب بند العقد")
        filtered.forEach { row -> DrawTile(row) { if (row.draw.status == DrawStatus.PENDING_SIGNATURE) signRow = row } }
        Spacer(Modifier.height(16.dp))
        NoteBox("السحب يُخصم من «الرصيد المتاح» مباشرة، ولا يحتاج موافقة بقية الشركاء. الإلغاء يعيد الرصيد ويُسجَّل في التدقيق.")
        Spacer(Modifier.height(16.dp))
    }

    signRow?.let { row ->
        SignatureDialog(container, row, onDismiss = { signRow = null })
    }
}

@Composable
private fun DrawTile(row: DrawRow, onClick: () -> Unit) {
    val t = LocalThemeTokens.current
    val d = row.draw
    Row(
        Modifier.fillMaxWidth().padding(bottom = 7.dp)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f))
            .clickable { onClick() }.padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(row.partnerName, "#7C3AED")
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(row.partnerName, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
            Text(
                "${row.methodName} · ${DateUtils.full(java.time.Instant.ofEpochMilli(d.requestedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay())}" +
                    if (d.attachmentId != null) " · 📎" else "",
                style = MaterialTheme.typography.labelSmall, color = t.muted
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.format(d.amount), style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            StatusBadge(
                if (d.status == DrawStatus.PENDING_SIGNATURE) "بانتظار التوقيع" else "مُعتمد ✓",
                if (d.status == DrawStatus.PENDING_SIGNATURE) t.secondary else Color(0xFF2E9E63)
            )
        }
    }
}

@Composable
private fun DrawFormScreen(container: AppContainer, onDone: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val partners by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val methods by container.database.paymentDao().observeMethods().collectAsStateWithLifecycle(initialValue = emptyList())
    var partnerIndex by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val value = Money.parseInput(amount) ?: 0
    val available = partners.getOrNull(partnerIndex)?.available ?: 0

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("سحب جديد", "يُسجَّل فوراً بحالة بانتظار التوقيع", onBack = onDone)
        Column(Modifier.padding(14.dp)) {
            if (partners.isEmpty()) { EmptyState("لا شركاء"); return@Column }
            LabeledChoices("الشريك", partners.map { it.partner.shortName }, partnerIndex) { partnerIndex = it }
            Spacer(Modifier.height(6.dp))
            StatCard("الرصيد المتاح", Money.format(available) + " ر.ي", modifier = Modifier.fillMaxWidth(),
                accent = if (available > 0) t.primary else Color(0xFFD93036),
                caption = "الرصيد − السحوبات المعلّقة")
            Spacer(Modifier.height(10.dp))
            QatTextField("المبلغ", amount, { amount = it.filter { c -> c.isDigit() } }, numeric = true, placeholder = "0",
                isError = value > available,
                supporting = when {
                    value > available -> "أكبر من المتاح — سيُسجَّل بقرار المحاسب مع تحذير"
                    else -> null
                })
            Spacer(Modifier.height(10.dp))
            LabeledChoices("طريقة الصرف", methods.map { it.name }, methodIndex) { methodIndex = it }
            Spacer(Modifier.height(10.dp))
            QatTextField("ملاحظة / رقم مستند (اختياري)", note, { note = it })
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("تسجيل السحب (بانتظار التوقيع)", Modifier.fillMaxWidth(), enabled = value > 0) {
                val method = methods.getOrNull(methodIndex) ?: return@PrimaryButton
                val card = partners.getOrNull(partnerIndex) ?: return@PrimaryButton
                scope.launch {
                    container.operations.recordDraw(
                        partnerId = card.partner.id, amount = value, paymentMethodId = method.id,
                        drawType = if (method.kind == ye.qatledger.domain.model.PaymentKind.CASH) DrawType.CASH else DrawType.WALLET_TRANSFER,
                        note = note.ifBlank { null }
                    )
                    onDone()
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** حوار التوقيع: تأكيد الشريك + بصمة رقمية تُخزَّن مع السحب */
@Composable
private fun SignatureDialog(container: AppContainer, row: DrawRow, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var signed by remember { mutableStateOf(false) }
    val d = row.draw

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.backgroundSample).clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp)
        ) {
            Text("توقيع السحب", style = MaterialTheme.typography.titleLarge, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            DetailRow("الشريك", row.partnerName)
            DetailRow("المبلغ", Money.format(d.amount) + " ر.ي", emphasis = true)
            DetailRow("الطريقة", row.methodName)
            Spacer(Modifier.height(10.dp))
            NoteBox(
                "بالضغط على «أوقّع» يقر الشريك بأنه استلم هذا المبلغ، ويُسجَّل التوقيع ببصمة رقمية ووقت.\n" +
                    "هذا التوقيع الإلكتروني مُعتمد بالتراضي بين الأطراف حسب بند العقد، وليس توقيعاً رسمياً خارج التطبيق.",
                if (signed) Color(0xFF2E9E63) else null
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (signed) "تم التوقيع ✓" else "أوقّع وأعتمد السحب",
                modifier = Modifier.fillMaxWidth(),
                enabled = !signed
            ) {
                scope.launch {
                    val hash = ye.qatledger.core.util.Signature.hash(
                        drawId = d.id, partnerId = d.partnerId, amount = d.amount,
                        at = System.currentTimeMillis(), previous = d.signatureHash
                    )
                    container.operations.signDraw(
                        d.id, ye.qatledger.domain.model.ContractSignMethod.CONFIRM, hash
                    )
                    signed = true
                    kotlinx.coroutines.delay(900)
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إغلاق", Modifier.fillMaxWidth()) { onDismiss() }
            Spacer(Modifier.height(8.dp))
        }
    }
}
