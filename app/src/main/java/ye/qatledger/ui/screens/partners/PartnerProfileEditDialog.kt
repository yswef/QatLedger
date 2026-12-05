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
import kotlinx.coroutines.launch
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.repository.PartnerCard
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * تعديل بيانات الشريك: الاسم الكامل، الاسم المختصر، الهاتف،
 * وأرقام محافظه (جيب/جوالي/ون كاش/كريمي) — كلها تُحفظ محلياً وتظهر في ملفه.
 */
@Composable
fun PartnerProfileEditDialog(
    container: AppContainer,
    card: PartnerCard,
    onDismiss: () -> Unit
) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val p = card.partner

    var fullName by remember { mutableStateOf(p.fullName) }
    var shortName by remember { mutableStateOf(p.shortName) }
    var phone by remember { mutableStateOf(p.phone ?: "") }
    var wallets by remember { mutableStateOf(p.walletNumbers.joinToString(" ، ")) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp)
                .clip(RoundedCornerShape(t.radius))
                .background(t.surfaceSolid).padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("بيانات الشريك", style = MaterialTheme.typography.titleMedium, color = t.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            QatTextField("الاسم الكامل", fullName, { fullName = it })
            Spacer(Modifier.height(8.dp))
            QatTextField("الاسم المختصر (يظهر في الأزرار)", shortName, { shortName = it.take(12) })
            Spacer(Modifier.height(8.dp))
            QatTextField("رقم الهاتف", phone, { phone = it.filter { c -> c.isDigit() || c == '+' } }, numeric = true)
            Spacer(Modifier.height(8.dp))
            QatTextField(
                "أرقام محافظه (افصل بينها بفاصلة)",
                wallets,
                { wallets = it },
                placeholder = "مثال: 777123456 ، 733987654"
            )
            error?.let { Spacer(Modifier.height(8.dp)); NoteBox(it, Color(0xFFD93036)) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("حفظ", Modifier.fillMaxWidth(), enabled = fullName.isNotBlank() && shortName.isNotBlank()) {
                if (fullName.isBlank() || shortName.isBlank()) {
                    error = "الاسم الكامل والاسم المختصر مطلوبان"
                    return@PrimaryButton
                }
                scope.launch {
                    container.partners.updateProfile(
                        partnerId = p.id,
                        fullName = fullName.trim(),
                        shortName = shortName.trim(),
                        phone = phone.ifBlank { null },
                        walletNumbers = wallets.split("،", ",").map { it.trim() }.filter { it.isNotBlank() }
                    )
                    onDismiss()
                }
            }
            Spacer(Modifier.height(6.dp))
            SecondaryButton("إلغاء", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
