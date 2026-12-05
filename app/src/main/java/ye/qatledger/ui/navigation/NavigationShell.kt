package ye.qatledger.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ye.qatledger.ui.theme.LocalThemeTokens
import ye.qatledger.ui.theme.NavStyle
import ye.qatledger.ui.theme.Preset
import ye.qatledger.ui.theme.glassSurface

/**
 * الهيكل التنقّلي — يغيّر شكله بالكامل حسب الثيم:
 *  - TOP_TABS: تبويبات علوية أفقية (نيون سايبر، ذهبي فاخر)
 *  - BOTTOM_BAR: شريط سفلي ثابت (زجاج محيط فاتح، غروب دافئ)
 *  - FLOATING_DOCK: شريط عائم وسط الأسفل (زجاج أورورا، بنفسجي عصري)
 *  - SIDE_DRAWER: قائمة جانبية (مودرن مينيمال)
 *  - ICON_RAIL: شريط أيقونات ضيق (نيومورفيزم)
 *
 * على التابلت/العرض العريض تتحول القائمة الجانبية إلى قائمة كاملة.
 */
@Composable
fun NavigationShell(
    preset: Preset,
    current: Dest,
    onSelect: (Dest) -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val t = LocalThemeTokens.current
    val items = Dest.entries

    when (preset.tokens.navStyle) {
        NavStyle.TOP_TABS -> Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            TopTabs(items, current, onSelect, preset)
            content(PaddingValues(top = 0.dp))
        }

        NavStyle.BOTTOM_BAR -> Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content(PaddingValues(bottom = 0.dp)) }
            BottomBar(items, current, onSelect, preset)
        }

        NavStyle.FLOATING_DOCK -> Box(Modifier.fillMaxSize()) {
            content(PaddingValues(bottom = 92.dp))
            FloatingDock(
                items, current, onSelect, preset,
                Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp, start = 12.dp, end = 12.dp)
            )
        }

        NavStyle.SIDE_DRAWER -> Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content(PaddingValues()) }
            SidePanel(
                items, current, onSelect, preset, wide = true,
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
            )
        }

        NavStyle.ICON_RAIL -> Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content(PaddingValues()) }
            SidePanel(
                items, current, onSelect, preset, wide = false,
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
            )
        }
    }
}

/** ───────────── تبويبات علوية ───────────── */
@Composable
private fun TopTabs(items: List<Dest>, current: Dest, onSelect: (Dest) -> Unit, preset: Preset) {
    val t = preset.tokens
    Column(
        Modifier
            .fillMaxWidth()
            .background(t.navSurface)
            .padding(top = 6.dp, bottom = 4.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { d ->
                val on = d == current
                Row(
                    Modifier
                        .clip(RoundedCornerShape(t.radius * 0.65f))
                        .background(if (on) t.accentBrush else SolidColor(Color.Transparent))
                        .clickable { onSelect(d) }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        d.icon, d.label,
                        tint = if (on) t.onPrimary else t.muted,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        d.label,
                        color = if (on) t.onPrimary else t.muted,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** ───────────── شريط سفلي ───────────── */
@Composable
private fun BottomBar(items: List<Dest>, current: Dest, onSelect: (Dest) -> Unit, preset: Preset) {
    val t = preset.tokens
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(t.navSurface)
                .horizontalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEach { d ->
                val on = d == current
                Column(
                    Modifier
                        .width(60.dp)
                        .clip(RoundedCornerShape(t.smallRadius))
                        .clickable { onSelect(d) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (on) {
                        Icon(d.icon, d.label, tint = t.primary, modifier = Modifier.size(22.dp))
                    } else {
                        Icon(d.icon, d.label, tint = t.muted, modifier = Modifier.size(21.dp))
                    }
                    Text(
                        d.label,
                        fontSize = 9.5.sp,
                        color = if (on) t.primary else t.muted,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** ───────────── شريط عائم ───────────── */
@Composable
private fun FloatingDock(
    items: List<Dest>,
    current: Dest,
    onSelect: (Dest) -> Unit,
    preset: Preset,
    modifier: Modifier = Modifier
) {
    val t = preset.tokens
    Row(
        modifier
            .fillMaxWidth()
            .glassSurface(t, corner = 34.dp)
            .navigationBarsPadding()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { d ->
            val on = d == current
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) t.accentBrush else SolidColor(Color.Transparent))
                    .clickable { onSelect(d) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    d.icon, d.label,
                    tint = if (on) t.onPrimary else t.muted,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

/** ───────────── قائمة جانبية / شريط أيقونات ───────────── */
@Composable
private fun SidePanel(
    items: List<Dest>,
    current: Dest,
    onSelect: (Dest) -> Unit,
    preset: Preset,
    wide: Boolean,
    modifier: Modifier = Modifier
) {
    val t = preset.tokens
    val width = if (wide) 118.dp else 58.dp
    Column(
        modifier
            .width(width)
            .fillMaxHeight()
            .background(t.navSurface)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp, horizontal = if (wide) 6.dp else 4.dp)
    ) {
        if (wide) {
            Text(
                "دفتر القات",
                color = t.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 10.dp)
            )
        }
        items.forEach { d ->
            val on = d == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(t.smallRadius))
                    .background(if (on) t.accentBrush else SolidColor(Color.Transparent))
                    .clickable { onSelect(d) }
                    .padding(horizontal = if (wide) 9.dp else 0.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (wide) Arrangement.spacedBy(7.dp) else Arrangement.Center
            ) {
                Icon(
                    d.icon, d.label,
                    tint = if (on) t.onPrimary else t.muted,
                    modifier = Modifier.size(if (wide) 18.dp else 21.dp)
                )
                if (wide) {
                    Text(
                        d.label,
                        color = if (on) t.onPrimary else t.muted,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
