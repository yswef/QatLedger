package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ye.qatledger.ui.theme.*

/**
 * شاشة الثيمات — شاشة كاملة تعرض الثمانية كبطاقات معاينة حقيقية
 * (خلفية الثيم + نموذج بطاقة + شريط تنقله المصغّر + الاسم + نمط التنقل).
 * اختيار واحد فقط، ويُحفظ في Room ويُطبَّق فوراً.
 */
@Composable
fun ThemesScreen(
    currentThemeId: String,
    onBack: () -> Unit,
    onPick: (String) -> Unit
) {
    val active = LocalThemeTokens.current

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        // ── الترويسة ─────────────────────────────────────────
        Row(
            Modifier
                .fillMaxWidth()
                .background(active.navSurface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(50)).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = active.text)
            }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("الثيم", style = MaterialTheme.typography.titleLarge, color = active.text, fontWeight = FontWeight.Bold)
                Text(
                    "اختر ثيماً واحداً من الثمانية — يُحفظ ويُطبَّق فوراً",
                    style = MaterialTheme.typography.labelSmall, color = active.muted
                )
            }
        }

        Column(Modifier.padding(14.dp)) {
            ThemePresets.all.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { preset ->
                        ThemeCard(
                            preset = preset,
                            selected = preset.id == currentThemeId,
                            modifier = Modifier.weight(1f),
                            onClick = { onPick(preset.id) }
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(active.smallRadius))
                    .background(active.primary.copy(alpha = 0.10f))
                    .padding(11.dp)
            ) {
                Text(
                    "الثيمات الزجاجية تستخدم ضبابية حقيقية على أندرويد 12+، وعلى الإصدارات الأقدم بديلاً شبه شفاف لضمان وضوح النص.",
                    style = MaterialTheme.typography.bodySmall, color = active.text
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ThemeCard(
    preset: Preset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tt = preset.tokens
    val accent = LocalThemeTokens.current
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier
            .clip(shape)
            .background(tt.backgroundSample.copy(alpha = 1f))
            .then(
                if (selected) Modifier.border(2.5.dp, accent.primary, shape)
                else Modifier.border(1.dp, accent.border.copy(alpha = 0.5f), shape)
            )
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        // ── معاينة مصغّرة حقيقية ────────────────────────────
        Box(
            Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tt.backgroundBrush)
                .padding(7.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                // بطاقة نموذجية
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(tt.smallRadius))
                        .background(tt.surface)
                        .border(1.dp, tt.border, RoundedCornerShape(tt.smallRadius))
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier
                            .weight(1f).height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(tt.gradient)
                    )
                    Box(
                        Modifier
                            .weight(1f).height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(tt.surface.copy(alpha = 0.75f))
                    )
                }
                Spacer(Modifier.weight(1f))
                // معاينة نمط التنقل
                NavMini(tt)
            }
        }

        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                preset.name,
                color = if (selected) accent.primary else tt.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Text("✓", color = accent.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(tt.gradient))
            Text(
                navLabel(tt.navStyle),
                color = accent.muted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
        Text(
            "${radiusLabel(tt.radius.value)} · ${if (tt.isDark) "داكن" else "فاتح"}",
            color = accent.muted.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

/** معاينة مصغّرة لنمط التنقل داخل بطاقة الثيم */
@Composable
private fun NavMini(tt: ThemeTokens) {
    val barColor = tt.navSurface
    val item = tt.primary
    when (tt.navStyle) {
        NavStyle.TOP_TABS -> Row(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(barColor),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(4) { Box(Modifier.weight(1f).fillMaxHeight().background(if (it == 0) item else Color.Transparent)) }
        }
        NavStyle.BOTTOM_BAR -> Row(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(barColor)
        ) {
            repeat(4) { Box(Modifier.weight(1f).fillMaxHeight().background(if (it == 0) item.copy(alpha = 0.55f) else Color.Transparent)) }
        }
        NavStyle.FLOATING_DOCK -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(
                Modifier.width(64.dp).height(11.dp).clip(RoundedCornerShape(50)).background(barColor),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { Box(Modifier.size(4.dp).clip(RoundedCornerShape(50)).background(item.copy(alpha = if (it == 0) 1f else 0.5f))) }
            }
        }
        NavStyle.SIDE_DRAWER -> Row(
            Modifier.fillMaxWidth().height(26.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                Modifier.width(40.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(barColor),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(4) { Box(Modifier.fillMaxWidth().height(4.dp).background(if (it == 0) item else Color.Transparent)) }
            }
        }
        NavStyle.ICON_RAIL -> Row(
            Modifier.fillMaxWidth().height(26.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                Modifier.width(14.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(barColor),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(4) { Box(Modifier.fillMaxWidth().height(4.dp).background(if (it == 0) item else Color.Transparent)) }
            }
        }
    }
}

private fun navLabel(style: NavStyle): String = when (style) {
    NavStyle.TOP_TABS -> "تبويبات علوية"
    NavStyle.BOTTOM_BAR -> "شريط سفلي"
    NavStyle.FLOATING_DOCK -> "شريط عائم"
    NavStyle.SIDE_DRAWER -> "قائمة جانبية"
    NavStyle.ICON_RAIL -> "شريط أيقونات"
}

private fun radiusLabel(radius: Float): String = "${radius.toInt()}px"
