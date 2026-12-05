package ye.qatledger.ui.screens.partners

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.pdf.ContractPdfWriter
import ye.qatledger.domain.model.Labels
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * شاشة العقد:
 *  • البنود + الأدوار + ما قدّمه كل شريك (تُولَّد من البيانات الفعلية).
 *  • زر «إنشاء PDF مصمّم» ثم مشاركة الملف (صيغة PDF جاهزة للطباعة والحفظ).
 *  • التوقيع: زر واحد لكل شريك → تُفتح صفحة بيضاء يوقّع فيها بإصبعه،
 *    ويُدرج توقيعه داخل العقد نفسه.
 *  • بعد أول توقيع: العقد يُقفل ولا يُعاد توليده أو تعديله (يظهر ذلك بوضوح).
 */
@Composable
fun ContractScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val versions by container.contracts.observeVersions().collectAsStateWithLifecycle(initialValue = emptyList())
    val people by container.partners.observeAllPeople().collectAsStateWithLifecycle(initialValue = emptyList())
    val cards by container.partners.observeCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)

    var versionId by remember { mutableStateOf<Long?>(null) }
    var signing by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }


    val partners = people.filter { it.role == ye.qatledger.domain.model.PartnerRole.PARTNER }

    // إنشاء/جلب المسوّدة تلقائياً
    LaunchedEffect(versions.size) {
        if (versionId == null) {
            val id = withContext(Dispatchers.IO) { container.contracts.createDraft() }
            versionId = id
        }
    }
    val vid = versionId
    val sigs by (if (vid != null) container.contracts.observeSignatureMap(vid) else kotlinx.coroutines.flow.flowOf(emptyMap<Long, ye.qatledger.data.local.entity.ContractSignatureEntity>()))
        .collectAsStateWithLifecycle(initialValue = emptyMap())
    val version = versions.firstOrNull { it.id == vid }
    // البنود المحفوظة مع النسخة (لا تُعاد كتابتها بعد التوقيع)
    val generatedClauses = remember(version?.id) { versionClausesOf(version?.payloadJson) }
    val locked = sigs.isNotEmpty()

    // صفحة التوقيع المنفصلة (صفحة بيضاء)
    signing?.let { partnerId ->
        SignaturePage(
            name = people.firstOrNull { it.id == partnerId }?.fullName ?: "شريك",
            onBack = { signing = null },
            onSave = { encoded ->
                val id = vid ?: return@SignaturePage
                scope.launch {
                    val res = container.contracts.sign(id, partnerId, encoded)
                    message = res.fold(
                        onSuccess = { "تم التوقيع — العقد الآن مقفل ولا يقبل التعديل" },
                        onFailure = { it.message ?: "تعذّر التوقيع" }
                    )
                    signing = null
                }
            }
        )
        return
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader(
            "عقد الشراكة",
            if (version != null) "النسخة ${version.versionNo} · ${if (locked) "موقّع ومقفل 🔒" else "مسوّدة قابلة للتوقيع"}" else "جارٍ التوليد…",
            onBack
        )
        Column(Modifier.padding(14.dp)) {

            // حالة العقد
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                    .background(if (locked) Color(0xFF2E9E63).copy(alpha = 0.12f) else t.primary.copy(alpha = 0.10f))
                    .padding(12.dp)
            ) {
                Text(
                    if (locked) "🔒 العقد موقّع — لا يمكن تعديل بنوده أو إعادة توليده"
                    else "✍️ لم يوقّع أحد بعد — يمكن توليد نسخة جديدة بعد تعديل الأدوار والمساهمات",
                    style = MaterialTheme.typography.labelLarge, color = if (locked) Color(0xFF2E9E63) else t.primary,
                    fontWeight = FontWeight.Bold
                )
                version?.let {
                    Text(
                        "بصمة: ${it.hash.take(24).uppercase()}",
                        style = MaterialTheme.typography.labelSmall, color = t.muted, fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    if (busy) "جارٍ…" else "📄 إنشاء PDF مصمّم",
                    Modifier.weight(1f),
                    enabled = !busy
                ) {
                    val id = vid ?: return@PrimaryButton
                    busy = true
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            runCatching {
                                val data = container.contracts.buildPdfData(context, id)
                                ContractPdfWriter.write(context, data, "عقد-الشراكة-${data.versionNo}.pdf")
                            }.getOrNull()
                        }
                        busy = false
                        if (file == null) { message = "تعذّر إنشاء الملف"; return@launch }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "عقد الشراكة")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة العقد PDF"))
                        message = "تم إنشاء PDF (${file.length() / 1024} ك.ب) — الحجم والترتيب جاهزان للطباعة"
                    }
                }
                SecondaryButton("تعديل الأدوار", Modifier.weight(1f)) {
                    // الأدوار تُعدَّل من ملف الشريك
                    message = "الأدوار تُعدَّل من: الشركاء ← ملف الشريك ← الأدوار"
                }
            }

            message?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFF2E9E63)) }

            // أطراف العقد
            SectionHeader("الأطراف والتوقيع", "${sigs.size}/${partners.size} وقّعوا")
            partners.forEach { p ->
                val sig = sigs[p.id]
                LedgerRow(
                    title = p.fullName,
                    subtitle = if (sig != null)
                        "وقّع ${DateUtils.full(java.time.Instant.ofEpochMilli(sig.signedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay())}"
                    else "لم يوقّع بعد",
                    value = if (sig != null) "موقّع ✓" else "بانتظار",
                    valueColor = if (sig != null) Color(0xFF2E9E63) else Color(0xFFE0A526),
                    showChevron = false
                )
            }
            Spacer(Modifier.height(8.dp))
            if (!locked) {
                PrimaryButton("✍️ توقيع بخط اليد", Modifier.fillMaxWidth(), enabled = partners.isNotEmpty()) {
                    if (partners.size == 1) signing = partners.first().id
                    else pendingPicker = true
                }
            } else {
                NoteBox("لتعديل أي بند بعد التوقيع: يُنشأ «ملحق» موقّع جديد، ولا يُعاد كتابة العقد الموقّع.")
            }
            if (sigs.size in 1 until partners.size) {
                Spacer(Modifier.height(6.dp))
                PrimaryButton("✍️ توقيع الشريك التالي", Modifier.fillMaxWidth()) { pendingPicker = true }
            }

            // البنود
            SectionHeader("بنود العقد", "${generatedClauses.size} مادة")
            generatedClauses.forEachIndexed { i, (head, text) ->
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 7.dp)
                        .clip(RoundedCornerShape(t.smallRadius))
                        .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(12.dp)
                ) {
                    Text("المادة ${i + 1} — $head", style = MaterialTheme.typography.titleSmall, color = t.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = t.text, lineHeight = 21.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            NoteBox("⚖️ بند تنظيمي عام بين الأطراف بالتراضي، وليس بديلاً عن مراجعة محامٍ مرخّص في الجمهورية اليمنية.")
            Spacer(Modifier.height(20.dp))
        }
    }

    if (pendingPicker) {
        PartnerPickerDialog(
            partners = partners,
            excluded = sigs.keys,
            onDismiss = { pendingPicker = false },
            onPick = { id -> pendingPicker = false; signing = id }
        )
    }
}

/** صفحة بيضاء كاملة: يوقّع الشريك بإصبعه ثم يُحفظ خطه في العقد */
@Composable
private fun SignaturePage(
    name: String,
    onBack: () -> Unit,
    onSave: (String) -> Unit
) {
    val t = LocalThemeTokens.current
    var encoded by remember { mutableStateOf("") }
    var hasInk by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(18.dp)
    ) {
        Text("توقيع: $name", color = Color(0xFF12263A), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "اقرأ بنود العقد أولاً، ثم وقّع بإصبعك داخل المربع. بعد الحفظ يُقفل العقد.",
            color = Color(0xFF5A6A7A), style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(14.dp))
        SignaturePad(
            modifier = Modifier.fillMaxWidth(),
            onStrokeCountChange = { hasInk = it > 0 },
            onEncodedChange = { encoded = it }
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "التاريخ: ${DateUtils.arabicFull(DateUtils.today())}",
            color = Color(0xFF5A6A7A), style = MaterialTheme.typography.labelMedium
        )
        Spacer(Modifier.weight(1f))
        PrimaryButton("حفظ التوقيع", Modifier.fillMaxWidth(), enabled = hasInk) { onSave(encoded) }
        Spacer(Modifier.height(8.dp))
        SecondaryButton("رجوع بدون توقيع", Modifier.fillMaxWidth(), onClick = onBack)
    }
}

/** اختيار الشريك الذي سيوقّع (يُستثنى من وقّعوا) */
@Composable
private fun PartnerPickerDialog(
    partners: List<ye.qatledger.data.local.entity.PartnerEntity>,
    excluded: Set<Long>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val t = LocalThemeTokens.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text("من سيوقّع الآن؟", style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            partners.filter { it.id !in excluded }.forEach { p ->
                SecondaryButton(p.fullName, Modifier.fillMaxWidth().padding(bottom = 6.dp)) { onPick(p.id) }
            }
            Spacer(Modifier.height(4.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

/** يستخرج البنود من النص المحفوظ مع النسخة (مصدر الحقيقة لما وُقّع) */
private fun versionClausesOf(payload: String?): List<Pair<String, String>> {
    if (payload.isNullOrBlank()) return emptyList()
    val clauses = mutableListOf<Pair<String, String>>()
    var currentHead: String? = null
    val body = StringBuilder()
    payload.lineSequence().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("المادة ")) {
            currentHead?.let { clauses.add(it to body.toString().trim()) }
            body.clear()
            currentHead = trimmed.substringAfter("—").trim()
        } else if (currentHead != null) {
            if (trimmed.isNotBlank() && !trimmed.startsWith("====")) body.appendLine(trimmed)
        }
    }
    currentHead?.let { clauses.add(it to body.toString().trim()) }
    return clauses
}
