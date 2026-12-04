package ye.qatledger.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.data.repository.AppSettings
import ye.qatledger.domain.model.Labels
import ye.qatledger.ui.components.SectionHeader
import ye.qatledger.ui.screens.wallets.ExpensesScreen
import ye.qatledger.domain.model.ReserveMode
import ye.qatledger.domain.model.StockDisposition
import ye.qatledger.ui.theme.LocalThemeTokens
import ye.qatledger.ui.theme.NavStyle
import ye.qatledger.ui.theme.ThemePresets

/**
 * الإعدادات: صفوف عادية مباشرة — بدون قوائم منسدلة أو مفاتيح لاختيار الثيم.
 * الصف الأول المطلوب: «الثيم» يعرض اسم الثيم الحالي وعند النقر يفتح الشاشة الكاملة.
 * باقي الصفوف تعرض قيمتها الحقيقية من قاعدة البيانات.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    container: AppContainer,
    onOpenThemes: () -> Unit
) {
    val t = LocalThemeTokens.current
    val preset = ThemePresets.byId(settings.themeId)
    var showAudit by remember { mutableStateOf(false) }
    var showExpenses by remember { mutableStateOf(false) }
    var showSecurity by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showRates by remember { mutableStateOf(false) }
    var showPeriod by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showReserve by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (showThemes) {
        ThemesScreen(
            currentThemeId = preset.id,
            onBack = { showThemes = false },
            onPick = { id -> scope.launch { container.settings.setTheme(id) } }
        )
        return
    }

    if (showAudit) {
        AuditLogScreen(container, onBack = { showAudit = false })
        return
    }
    if (showSecurity) {
        SecurityScreen(container, onBack = { showSecurity = false })
        return
    }
    if (showBackup) {
        BackupScreen(container, onBack = { showBackup = false })
        return
    }
    if (showPeriod) {
        PeriodScreen(container, onBack = { showPeriod = false })
        return
    }
    if (showReminder) {
        ReminderScreen(container, onBack = { showReminder = false })
        return
    }
    if (showReserve) {
        ReserveScreen(container, onBack = { showReserve = false })
        return
    }
    if (showRates) {
        RatesScreen(container, onBack = { showRates = false })
        return
    }
    if (showExpenses) {
        ExpensesScreen(container, onBack = { showExpenses = false })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("كل الإعدادات تُحفظ محلياً وتُطبَّق فوراً", style = MaterialTheme.typography.bodySmall, color = t.muted)

        SectionHeader("المظهر")

        // ← الصف المطلوب صراحة: الثيم
        SettingsRow(
            icon = "🎨",
            title = "الثيم",
            value = preset.name,
            subtitle = "8 ثيمات · ${navStyleName(preset.tokens.navStyle)}",
            onClick = { showThemes = true },
            highlight = true,
            onClick = { onOpenThemes() }
        )

        SectionHeader("المال والتوزيع")
        SettingsRow(
            icon = "🏦", title = "الاحتياطي اليومي",
            value = if (settings.reserveMode == ReserveMode.FIXED) "ثابت" else "متغيّر",
            subtitle = "الهدف ${Money.format(settings.reserveTarget)} ر.ي · الرصيد ${Money.format(settings.reserveBalance)}",
            onClick = { showReserve = true }
        )
        SettingsRow(
            icon = "📆", title = "فترة توزيع الأرباح",
            value = Labels.profitPeriod[settings.profitPeriod] ?: "يومي",
            subtitle = "موحّدة للثلاثة · الأرصدة تُقيَّد يومياً وتُستحق في نهاية الفترة",
            onClick = { showPeriod = true }
        )
        SettingsRow(
            icon = "💱", title = "سعر الصرف",
            value = "1 ر.س = ${settings.sarRate}",
            subtitle = "1 $ = ${settings.usdRate} ر.ي · قابل للتعديل يدوياً",
            onClick = { showRates = true }
        )
        SettingsRow(
            icon = "🧾", title = "المصاريف التشغيلية",
            value = "سجل مستقل",
            subtitle = "مواصلات · أكل · إيجار · أخرى — تُخصم من ربح اليوم",
            onClick = { showExpenses = true }
        )
        SettingsRow(
            icon = "🌿", title = "القات المتبقي",
            value = if (settings.defaultStockDisposition == StockDisposition.LOSS) "خسارة فورية" else "ترحيل",
            subtitle = "الافتراضي كما اعتمدت — يمكن تغييره لكل يوم على حدة"
        )

        SectionHeader("الحماية والبيانات")
        SettingsRow(
            icon = "🔐", title = "قفل الدخول",
            value = if (settings.pinEnabled) "مفعّل" else "معطّل",
            subtitle = "PIN / بصمة",
            onClick = { showSecurity = true }
        )
        SettingsRow(
            icon = "🗄", title = "نسخ احتياطي",
            value = if (settings.lastBackupAt == 0L) "لم يُنشأ" else "آخر نسخة محفوظة",
            subtitle = "تصدير / استيراد ملف محلي ZIP",
            onClick = { showBackup = true }
        )
        SettingsRow(
            icon = "📜", title = "سجل التدقيق", value = "كل تعديل",
            subtitle = "إنشاء · تعديل · إلغاء · إقفال · توقيع",
            onClick = { showAudit = true }
        )
        SettingsRow(
            icon = "🔔", title = "تذكير يومي",
            value = if (settings.reminderEnabled) "%02d:%02d".format(settings.reminderHour, settings.reminderMinute) else "معطّل",
            subtitle = "إشعار مسائي لتسجيل حركة اليوم",
            onClick = { showReminder = true }
        )

        SectionHeader("الشركة")
        SettingsRow(icon = "🏢", title = "اسم الشركة", value = null, subtitle = settings.companyName)
        SettingsRow(icon = "📍", title = "مدينة الاعتماد", value = settings.city, subtitle = "موضع توقيع العقد")

        Spacer(Modifier.height(16.dp))
        CardNote(
            "⚖️ عقد الشراكة داخل التطبيق بند تنظيمي عام بين الأطراف، وليس بديلاً عن مراجعة محامٍ مرخّص في اليمن."
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "QatLedger · إصدار 1.0 · بيانات محلية بالكامل",
            style = MaterialTheme.typography.labelSmall, color = t.muted,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsRow(
    icon: String,
    title: String,
    value: String?,
    subtitle: String? = null,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val t = LocalThemeTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp)
            .clip(RoundedCornerShape(t.smallRadius))
            .background(
                if (highlight) t.primary.copy(alpha = 0.10f)
                else t.surface.copy(alpha = if (t.usesGlass) 0.55f else 1f)
            )
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(t.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = t.text, fontWeight = FontWeight.SemiBold)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = t.muted, maxLines = 2)
            }
        }
        value?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = t.primary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(4.dp))
        }
        if (onClick != null) {
            Text("‹", color = t.muted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CardNote(text: String) {
    val t = LocalThemeTokens.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.smallRadius))
            .background(t.secondary.copy(alpha = 0.10f))
            .padding(12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = t.text)
    }
}

private fun navStyleName(style: NavStyle): String = when (style) {
    NavStyle.TOP_TABS -> "تبويبات علوية"
    NavStyle.BOTTOM_BAR -> "شريط سفلي"
    NavStyle.FLOATING_DOCK -> "شريط عائم"
    NavStyle.SIDE_DRAWER -> "قائمة جانبية"
    NavStyle.ICON_RAIL -> "شريط أيقونات"
}
