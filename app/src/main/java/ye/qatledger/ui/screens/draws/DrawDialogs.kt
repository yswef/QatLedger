package ye.qatledger.ui.screens.draws

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ye.qatledger.core.money.Money
import ye.qatledger.domain.model.ContractSignMethod
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * حوار التوقيع: يعرض المبلغ والمتبقي، ويطلب اختيار أسلوب التوقيع.
 * التوقيع يُسجَّل ببصمة SHA-256 (المعرّف + الشريك + المبلغ + الوقت) في سجل التدقيق.
 */
@Composable
fun SignatureDialog(
    title: String,
    amount: Long,
    onDismiss: () -> Unit,
    onConfirm: (ContractSignMethod) -> Unit
) {
    val t = LocalThemeTokens.current
    var methodIndex by remember { mutableIntStateOf(0) }
    val methods = listOf(ContractSignMethod.PIN, ContractSignMethod.BIOMETRIC, ContractSignMethod.CONFIRM)
    val methodLabel = listOf("إدخال الرمز (PIN)", "بصمة الإصبع", "تأكيد رقمي داخل التطبيق")

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.cardRadius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Text(
                "${Money.format(amount)} ر.ي",
                style = MaterialTheme.typography.headlineSmall, color = t.primary, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            LabeledChoices("أسلوب التوقيع", methodLabel, methodIndex) { methodIndex = it }
            Spacer(Modifier.height(12.dp))
            NoteBox("بعد التأكيد تُسجَّل العملية «مُعتمد» مع بصمة رقمية في سجل التدقيق.")
            Spacer(Modifier.height(12.dp))
            PrimaryButton("تأكيد التوقيع", Modifier.fillMaxWidth()) {
                onConfirm(methods[methodIndex])
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

/** حوار تأكيد عام (يُستخدم للإلغاء والحذف المنطقي) */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false
) {
    val t = LocalThemeTokens.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(t.cardRadius))
                .background(t.surfaceSolid).padding(16.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = t.muted)
            Spacer(Modifier.height(14.dp))
            PrimaryButton(confirmText, Modifier.fillMaxWidth()) { onConfirm() }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("رجوع", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
