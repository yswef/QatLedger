package ye.qatledger.ui.screens.partners

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import ye.qatledger.data.local.entity.PartnerContributionEntity
import ye.qatledger.data.repository.PartnerCard
import ye.qatledger.domain.model.*
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * أدوار الشريك داخل الشركة: كل دور بسطر (شريك مالك، شراء، بيع، تقنية…)
 * وبيان أساس مشاركته: بالمال / بالجهد فقط / الاثنان.
 */
@Composable
fun PartnerRolesScreen(container: AppContainer, partnerId: Long, partnerName: String, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val roles by container.database.roleDao().observeByPartner(partnerId).collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("أدوار $partnerName", "ما وظيفته بالضبط في الشركة", onBack)
        Column(Modifier.padding(14.dp)) {
            if (roles.isEmpty()) EmptyState("لا أدوار مسجّلة", "أضف دوره: شراء، بيع، تقنية، محاسبة…")
            roles.forEach { r ->
                LedgerRow(
                    title = r.title?.takeIf { it.isNotBlank() } ?: (Labels.companyRole[r.role] ?: r.role.name),
                    subtitle = (Labels.companyRole[r.role] ?: "") +
                        " · " + (Labels.participation[r.participation] ?: "") +
                        (r.description?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    value = if (r.profitSharePercent > 0) "${r.profitSharePercent}%" else null,
                    showChevron = false,
                    trailing = {
                        Text(
                            "حذف", color = Color(0xFFD93036),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x14FF0000))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .then(Modifier)
                        )
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("＋ إضافة دور", Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(8.dp))
            NoteBox("«مشارك بالجهد فقط» يعني أنه ليس له رأس مال مسجَّل، ومساهمته مجهود/وقت. التوزيع يبقى بالتساوي كما اعتمدت.")
        }
    }

    if (adding) {
        RoleDialog(container, partnerId, onDismiss = { adding = false })
    }
}

@Composable
private fun RoleDialog(container: AppContainer, partnerId: Long, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    var roleIndex by remember { mutableIntStateOf(0) }
    var basisIndex by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var percent by remember { mutableStateOf("") }
    val roles = CompanyRole.entries
    val bases = ParticipationBasis.entries

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(t.radius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text("دور جديد", style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LabeledChoices(
                "الوظيفة",
                roles.take(5).map { Labels.companyRole[it] ?: it.name },
                roleIndex.coerceIn(0, 4)
            ) { roleIndex = it }
            Spacer(Modifier.height(6.dp))
            LabeledChoices("أخرى", roles.drop(5).map { Labels.companyRole[it] ?: it.name }, (roleIndex - 5).coerceAtLeast(0)) {
                roleIndex = it + 5
            }
            Spacer(Modifier.height(8.dp))
            LabeledChoices("المشاركة", bases.map { Labels.participation[it] ?: it.name }, basisIndex) { basisIndex = it }
            Spacer(Modifier.height(8.dp))
            QatTextField("وصف مختصر (اختياري)", title, { title = it })
            Spacer(Modifier.height(6.dp))
            QatTextField("تفاصيل إضافية (اختياري)", desc, { desc = it })
            Spacer(Modifier.height(6.dp))
            QatTextField("نسبة ربح خاصة % (اتركها فارغة للتساوي)", percent, { percent = it.filter { c -> c.isDigit() }.take(2) }, numeric = true)
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ الدور", Modifier.fillMaxWidth()) {
                scope.launch {
                    container.database.roleDao().insert(
                        ye.qatledger.data.local.entity.PartnerRoleEntity(
                            partnerId = partnerId,
                            role = roles[roleIndex],
                            title = title.ifBlank { null },
                            description = desc.ifBlank { null },
                            participation = bases[basisIndex],
                            profitSharePercent = percent.toIntOrNull() ?: 0,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

/**
 * ما قدّمه الشريك للشركة: تطبيق، أصل، معدة، جهد…
 * القيمة اختيارية (وإن كانت مجهولة تُكتب «غير محدَّدة» بصراحة).
 */
@Composable
fun ContributionsScreen(
    container: AppContainer,
    partnerId: Long? = null,
    partnerName: String? = null,
    onBack: () -> Unit
) {
    val t = LocalThemeTokens.current
    val all by container.database.contributionDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val people by container.partners.observeAllPeople().collectAsStateWithLifecycle(initialValue = emptyList())
    val total by container.database.contributionDao().observeValuedTotal().collectAsStateWithLifecycle(initialValue = 0L)
    var adding by remember { mutableStateOf(false) }
    val items = if (partnerId == null) all else all.filter { it.partnerId == partnerId }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader(
            if (partnerName == null) "مساهمات الشركاء" else "مساهمات $partnerName",
            "ما قدّمه كل واحد للشركة — بالقيمة إن كانت معلومة",
            onBack
        )
        Column(Modifier.padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("مساهمة مُقيَّمة", Money.compact(total), modifier = Modifier.weight(1f))
                StatCard("عدد البنود", "${items.size}", modifier = Modifier.weight(1f), accent = t.secondary)
            }
            Spacer(Modifier.height(8.dp))
            items.forEach { c ->
                val who = people.firstOrNull { it.id == c.partnerId }?.shortName ?: "شريك"
                LedgerRow(
                    title = c.title,
                    subtitle = "$who · ${Labels.contributionKind[c.kind] ?: ""}" +
                        (c.description?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    value = if (c.isValued) Money.format(c.value) else "بلا قيمة",
                    valueColor = if (c.isValued) t.primary else t.muted,
                    showChevron = false
                )
            }
            if (items.isEmpty()) EmptyState("لا مساهمات مسجلة", "مثال: «تطبيق الهاتف» — بلا قيمة، أو «معدة» بقيمة معروفة")
            Spacer(Modifier.height(10.dp))
            PrimaryButton("＋ تسجيل مساهمة", Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(8.dp))
            NoteBox("المساهمة لا تغيّر رصيد الشريك تلقائياً — هي بيان لما قدّمه. إن أردت اعتبارها رأس مال، سجّلها أيضاً من «إضافة رأس مال».")
        }
    }

    if (adding) {
        ContributionDialog(container, partnerId, onDismiss = { adding = false })
    }
}

@Composable
private fun ContributionDialog(container: AppContainer, presetPartnerId: Long?, onDismiss: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val people by container.partners.observeAllPeople().collectAsStateWithLifecycle(initialValue = emptyList())
    val partners = people.filter { it.role == PartnerRole.PARTNER }
    var partnerIndex by remember { mutableIntStateOf(partners.indexOfFirst { it.id == presetPartnerId }.coerceAtLeast(0)) }
    var kindIndex by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var valued by remember { mutableStateOf(false) }
    val kinds = ContributionKind.entries

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(t.radius)).background(t.surfaceSolid).padding(16.dp)
        ) {
            Text("ما قدّمه للشركة", style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LabeledChoices("الشريك", partners.map { it.shortName }, partnerIndex.coerceIn(0, (partners.size - 1).coerceAtLeast(0))) { partnerIndex = it }
            Spacer(Modifier.height(8.dp))
            LabeledChoices("النوع", kinds.take(5).map { Labels.contributionKind[it] ?: it.name }, kindIndex) { kindIndex = it }
            Spacer(Modifier.height(6.dp))
            LabeledChoices("أنواع أخرى", kinds.drop(5).map { Labels.contributionKind[it] ?: it.name }, (kindIndex - 5).coerceAtLeast(0)) { kindIndex = it + 5 }
            Spacer(Modifier.height(8.dp))
            QatTextField("الوصف (مثال: تطبيق الهاتف / معدة / سيارة)", title, { title = it })
            Spacer(Modifier.height(6.dp))
            QatTextField("تفاصيل (اختياري)", desc, { desc = it })
            Spacer(Modifier.height(6.dp))
            LabeledChoices("القيمة", listOf("غير محدَّدة", "قيمة معروفة"), if (valued) 1 else 0) { valued = it == 1 }
            if (valued) {
                Spacer(Modifier.height(6.dp))
                QatTextField("القيمة بالريال", value, { value = it.filter { c -> c.isDigit() } }, numeric = true)
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                "حفظ",
                Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() && (partners.isNotEmpty()) && (!valued || (value.toLongOrNull() ?: 0) > 0)
            ) {
                scope.launch {
                    container.database.contributionDao().insert(
                        PartnerContributionEntity(
                            partnerId = partners[partnerIndex].id,
                            kind = kinds[kindIndex],
                            title = title.trim(),
                            description = desc.ifBlank { null },
                            value = if (valued) (value.toLongOrNull() ?: 0) else 0,
                            isValued = valued,
                            contributionDate = DateUtils.today(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
