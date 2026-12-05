package ye.qatledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ye.qatledger.core.money.Money
import ye.qatledger.ui.theme.LocalThemeTokens

/** حقل نصي موحّد يتبع الثيم */
@Composable
fun QatTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    numeric: Boolean = false,
    singleLine: Boolean = true,
    supporting: String? = null,
    isError: Boolean = false
) {
    val t = LocalThemeTokens.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = t.muted)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = placeholder?.let { { Text(it, color = t.muted.copy(alpha = 0.6f)) } },
            singleLine = singleLine,
            isError = isError,
            shape = RoundedCornerShape(t.smallRadius),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = t.text),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = t.primary,
                unfocusedBorderColor = t.border,
                focusedContainerColor = t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f),
                unfocusedContainerColor = t.surface.copy(alpha = if (t.usesGlass) 0.45f else 1f),
                cursorColor = t.primary,
                focusedTextColor = t.text,
                unfocusedTextColor = t.text
            )
        )
        supporting?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = if (isError) Color(0xFFD93036) else t.muted)
        }
    }
}

/** حقل مبلغ يعرض المكافئ بالريال السعودي والدولار أثناء الكتابة */
@Composable
fun MoneyField(
    label: String,
    raw: String,
    onRawChange: (String) -> Unit,
    sarRate: Long,
    usdRate: Long,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val amount = Money.parseInput(raw) ?: 0
    QatTextField(
        label = label,
        value = raw,
        onValueChange = { text -> onRawChange(text.filter { it.isDigit() }) },
        modifier = modifier,
        numeric = true,
        isError = isError,
        supporting = if (amount > 0) Money.dual(amount, sarRate, usdRate) else null
    )
}

/** اختيار من قائمة كشرائح أفقية */
@Composable
fun LabeledChoices(
    label: String,
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    val t = LocalThemeTokens.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = t.muted)
        Spacer(Modifier.height(5.dp))
        ChoiceChips(options = options, selectedIndex = selected, onSelect = onSelect)
    }
}

/** صف مفتاح/قيمة في شاشات التفاصيل */
@Composable
fun DetailRow(label: String, value: String, emphasis: Boolean = false, valueColor: Color? = null) {
    val t = LocalThemeTokens.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = t.muted)
        Text(
            value,
            style = if (emphasis) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = valueColor ?: if (emphasis) t.primary else t.text,
            fontWeight = if (emphasis) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** صندوق ملاحظة/تحذير */
@Composable
fun NoteBox(text: String, tint: Color? = null) {
    val t = LocalThemeTokens.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.smallRadius))
            .background((tint ?: t.primary).copy(alpha = 0.10f))
            .padding(11.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = t.text)
    }
}

/** شريط علوي لشاشة فرعية (رجوع + عنوان) */
@Composable
fun SubScreenHeader(title: String, subtitle: String? = null, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(t.navSurface)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(50)).clickable { onBack() },
            contentAlignment = Alignment.Center
        ) { Text("›", color = t.text, style = MaterialTheme.typography.headlineSmall) }
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = t.text, fontWeight = FontWeight.Bold)
            subtitle?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = t.muted) }
        }
    }
}
