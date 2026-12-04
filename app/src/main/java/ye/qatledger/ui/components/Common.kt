package ye.qatledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ye.qatledger.core.money.Money
import ye.qatledger.ui.theme.LocalThemeTokens
import ye.qatledger.ui.theme.glassSurface
import ye.qatledger.ui.theme.themeElevation

/** ─────────────────────────  عنوان قسم  ───────────────────────── */
@Composable
fun SectionHeader(title: String, trailing: String? = null, modifier: Modifier = Modifier) {
    val t = LocalThemeTokens.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = t.muted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        trailing?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = t.muted)
        }
    }
}

/** ─────────────────────────  بطاقة إحصائية  ───────────────────────── */
@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    accent: Color? = null,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val t = LocalThemeTokens.current
    val shape = RoundedCornerShape(t.radius)
    Column(
        modifier
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .glassSurface(t)
            .padding(horizontal = 12.dp, vertical = if (compact) 9.dp else 11.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = t.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = accent ?: t.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        caption?.let {
            Spacer(Modifier.height(2.dp))
            Text(it, style = MaterialTheme.typography.labelSmall, color = t.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** ─────────────────────────  صف دفتر (قابل للنقر)  ───────────────────────── */
@Composable
fun LedgerRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    dashed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val t = LocalThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .glassSurface(t, corner = t.smallRadius)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = t.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = t.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        value?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleSmall,
                color = valueColor ?: t.text,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        trailing?.invoke()
        if (showChevron && onClick != null) {
            Text("‹", color = t.muted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(if (dashed) 2.dp else 6.dp))
}

/** ─────────────────────────  زر أساسي / ثانوي  ───────────────────────── */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val t = LocalThemeTokens.current
    Box(
        modifier
            .height(48.dp)
            .themeElevation(t, corner = t.smallRadius)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(if (enabled) t.accentBrush else SolidColor(t.muted.copy(alpha = 0.3f)))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) t.onPrimary else t.muted,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val t = LocalThemeTokens.current
    Box(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(t.surface.copy(alpha = if (t.usesGlass) 0.6f else 1f))
            .border(1.dp, t.border, RoundedCornerShape(t.smallRadius))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = t.text, style = MaterialTheme.typography.labelLarge)
    }
}

/** ─────────────────────────  شرائح اختيار (Chips)  ───────────────────────── */
@Composable
fun ChoiceChips(
    options: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    val t = LocalThemeTokens.current
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selectedIndex
            Box(
                Modifier
                    .clip(RoundedCornerShape(t.radius))
                    .background(if (on) t.accentBrush else SolidColor(t.surface.copy(alpha = 0.7f)))
                    .border(1.dp, if (on) Color.Transparent else t.border, RoundedCornerShape(t.radius))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    label,
                    color = if (on) t.onPrimary else t.muted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

/** ─────────────────────────  شارة حالة  ───────────────────────── */
@Composable
fun StatusBadge(text: String, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(text, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** ─────────────────────────  دائرة أول حرف من الاسم  ───────────────────────── */
@Composable
fun AvatarCircle(name: String, colorHex: String?, size: Dp = 36.dp) {
    val t = LocalThemeTokens.current
    val color = remember(colorHex) {
        runCatching { Color(android.graphics.Color.parseColor(colorHex ?: "#2F7D5A")) }
            .getOrElse { t.primary }
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.take(1),
            color = color, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleSmall
        )
    }
}

/** ─────────────────────────  حالة فراغ  ───────────────────────── */
@Composable
fun EmptyState(text: String, hint: String? = null, modifier: Modifier = Modifier) {
    val t = LocalThemeTokens.current
    Column(
        modifier.fillMaxWidth().padding(vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("◌", fontSize = 34.sp, color = t.muted.copy(alpha = 0.6f))
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = t.muted, textAlign = TextAlign.Center)
        hint?.let {
            Spacer(Modifier.height(3.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = t.muted.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        }
    }
}

/** ─────────────────────────  نص مبلغ مع رمز العملة  ───────────────────────── */
@Composable
fun MoneyText(amount: Long, modifier: Modifier = Modifier, signed: Boolean = false, color: Color? = null) {
    val t = LocalThemeTokens.current
    val prefix = if (signed && amount > 0) "+" else ""
    Text(
        modifier = modifier,
        text = "$prefix${Money.format(amount)} ر.ي",
        color = color ?: when {
            !signed -> t.text
            amount > 0 -> Color(0xFF2E9E63)
            amount < 0 -> Color(0xFFD93036)
            else -> t.text
        },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
}

/** ─────────────────────────  فاصل رقيق  ───────────────────────── */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val t = LocalThemeTokens.current
    Box(modifier.fillMaxWidth().height(1.dp).background(t.border.copy(alpha = 0.5f)))
}
