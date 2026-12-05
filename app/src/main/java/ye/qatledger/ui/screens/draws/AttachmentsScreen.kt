package ye.qatledger.ui.screens.draws

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.local.entity.AttachmentEntity
import ye.qatledger.domain.model.AttachOwner
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens
import java.io.File

/**
 * مستندات سحب: إيصال موقَّع، صورة تحويل، إلخ.
 * كل مستند يُحفظ في مساحة التطبيق ويُربط بالعملية — لا يُرفع لأي مكان.
 */
@Composable
fun AttachmentsScreen(
    container: AppContainer,
    ownerId: Long,
    onBack: () -> Unit,
    owner: AttachOwner = AttachOwner.DRAW,
    title: String = "مستندات السحب #$ownerId"
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val existing by container.database.attachmentDao()
        .observeByOwner(owner, ownerId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var items by remember { mutableStateOf<List<AttachmentEntity>>(emptyList()) }
    LaunchedEffect(existing) { items = existing }
    val pick = rememberDocPicker { file ->
        scope.launch {
            container.saveAttachment(owner, ownerId, file)
        }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        SubScreenHeader(title, "صور محفوظة على الجهاز فقط", onBack)
        Column(Modifier.padding(14.dp)) {
            if (items.isEmpty()) EmptyState("لا مستندات", "أضف صورة الإيصال أو التحويل")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items) { att ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(t.smallRadius))
                            .background(t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DocThumb(
                            path = container.attachmentPath(att),
                            modifier = Modifier.size(84.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("مستند #${att.id}", style = MaterialTheme.typography.titleSmall, color = t.text)
                            Text("${att.sizeBytes / 1024} ك.ب", style = MaterialTheme.typography.labelSmall, color = t.muted)
                            Text(
                                "حذف",
                                color = Color(0xFFD93036),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("إضافة صورة مستند", Modifier.fillMaxWidth()) { pick() }
            Spacer(Modifier.height(8.dp))
            NoteBox("المستندات تبقى داخل التطبيق. عند مشاركة السحب أو تصدير نسخة احتياطية يمكن تضمينها معك.")
        }
    }
}
