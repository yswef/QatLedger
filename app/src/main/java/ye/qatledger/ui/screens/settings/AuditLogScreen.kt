package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.time.DateUtils
import ye.qatledger.domain.model.AuditAction
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** سجل التدقيق: كل إنشاء/تعديل/إلغاء/إقفال/توقيع — لا يُحذف منه شيء */
@Composable
fun AuditLogScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val logs by container.audit.observeRecent().collectAsStateWithLifecycle(initialValue = emptyList())

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("سجل التدقيق", "${logs.size} عملية مسجَّلة", onBack)
        Column(Modifier.padding(14.dp)) {
            if (logs.isEmpty()) EmptyState("السجل فارغ", "كل عملية ستُسجَّل هنا تلقائياً")
            logs.forEach { log ->
                val time = Instant.ofEpochMilli(log.createdAt).atZone(ZoneId.systemDefault())
                LedgerRow(
                    title = actionLabel(log.action) + " · " + entityLabel(log.entity),
                    subtitle = time.format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) +
                        (log.afterJson?.let { " · $it" } ?: "") +
                        (log.beforeJson?.let { " (قبل: $it)" } ?: ""),
                    showChevron = false
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun actionLabel(a: AuditAction): String = when (a) {
    AuditAction.CREATE -> "إنشاء"
    AuditAction.UPDATE -> "تعديل"
    AuditAction.VOID -> "إلغاء"
    AuditAction.DELETE -> "حذف"
    AuditAction.CLOSE_DAY -> "إقفال يوم"
    AuditAction.SIGN -> "توقيع"
    AuditAction.IMPORT -> "استيراد"
    AuditAction.EXPORT -> "تصدير"
    AuditAction.CRISIS_TOGGLE -> "تغيير وضع الأزمة"
    AuditAction.SETTINGS -> "إعدادات"
}

private fun entityLabel(e: String): String = when (e) {
    "purchase" -> "فاتورة شراء"
    "sale" -> "بيع"
    "draw" -> "سحب"
    "expense" -> "مصروف"
    "debt" -> "دين"
    "partner" -> "شريك"
    "supplier" -> "رعوي"
    "daily_closure" -> "إقفال اليوم"
    "contract" -> "عقد"
    "backup" -> "نسخة احتياطية"
    else -> e
}
