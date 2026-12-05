package ye.qatledger.ui.screens.home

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ye.qatledger.core.di.AppContainer
import ye.qatledger.core.money.Money
import ye.qatledger.core.time.DateUtils
import ye.qatledger.data.repository.DashboardState
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens
import ye.qatledger.ui.theme.glassSurface

/**
 * الرئيسية: كل الأرقام المهمة + رسم آخر 7 أيام + أزرار الإدخال السريع + تنبيهات.
 * كل الأرقام حقيقية من قاعدة البيانات (Room Flows) وليست ثابتة.
 */
@Composable
fun HomeScreen(container: AppContainer, onQuickAdd: (QuickAdd) -> Unit = {}) {
    val state by container.dashboard.observe().collectAsStateWithLifecycle(initialValue = DashboardState())
    val t = LocalThemeTokens.current

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // ── الترويسة ───────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "دفتر القات",
                    style = MaterialTheme.typography.headlineSmall,
                    color = t.text,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    DateUtils.arabicFull(state.today),
                    style = MaterialTheme.typography.bodySmall,
                    color = t.muted
                )
            }
            StatusBadge(
                text = if (state.isClosed) "أُقفل اليوم ✓" else "مفتوح",
                tint = if (state.isClosed) Color(0xFF2E9E63) else t.secondary
            )
        }

        Spacer(Modifier.height(12.dp))

        // ── بطاقات الإحصاء ─────────────────────────────────────
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(
                "مبيعات اليوم",
                Money.compact(state.salesTotal),
                caption = "≈ ${Money.format(state.salesTotal / state.sarRate.coerceAtLeast(1L))} ر.س",
                modifier = Modifier.weight(1f)
            )
            StatCard(
                "مشتريات القات",
                Money.compact(state.purchasesTotal),
                caption = "${state.qalagiQty} علاقي",
                accent = t.secondary,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(
                "مصاريف اليوم",
                Money.compact(state.expensesTotal),
                accent = Color(0xFFD93036),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                "الصافي التقديري",
                Money.compact(state.netToday),
                accent = if (state.netToday >= 0) Color(0xFF2E9E63) else Color(0xFFD93036),
                caption = "قبل الاحتياط والتوزيع",
                modifier = Modifier.weight(1f)
            )
        }

        // ── سطر العملة المزدوجة ───────────────────────────────
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .glassSurface(t, corner = t.smallRadius)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("1 ر.س = ${state.sarRate} ر.ي", style = MaterialTheme.typography.labelMedium, color = t.muted)
            Text("1 $ = ${state.usdRate} ر.ي", style = MaterialTheme.typography.labelMedium, color = t.muted)
        }

        // ── رسم آخر 7 أيام ────────────────────────────────────
        SectionHeader("آخر 7 أيام", "المبيعات اليومية")
        WeekBars(state)

        // ── المحافظ ───────────────────────────────────────────
        SectionHeader("النقد والمحافظ", "منفصلة كما في القرار")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("الكاش", Money.compact(state.cashBalance), modifier = Modifier.weight(1f), compact = true)
            StatCard("المحافظ الإلكترونية", Money.compact(state.walletsTotal), modifier = Modifier.weight(1f), compact = true, accent = t.secondary)
        }

        // ── الاحتياط ──────────────────────────────────────────
        SectionHeader("الاحتياطي اليومي", "الهدف ${Money.format(state.reserveTarget)}")
        val progress = if (state.reserveTarget > 0) (state.reserveBalance.toFloat() / state.reserveTarget).coerceIn(0f, 1f) else 0f
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(t, corner = t.smallRadius)
                .padding(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Money.format(state.reserveBalance) + " ر.ي", fontWeight = FontWeight.Bold, color = t.text, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (state.reserveGap > 0) "ناقص ${Money.compact(state.reserveGap)}" else "مكتمل",
                    color = if (state.reserveGap > 0) t.secondary else Color(0xFF2E9E63),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(Modifier.height(7.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(t.border.copy(alpha = 0.25f))) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(t.accentBrush)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "يُكمَّل النقص من ربح اليوم عند الإقفال فقط، ولا يُسحب من الاحتياط لتعويض خسارة.",
                style = MaterialTheme.typography.labelSmall, color = t.muted
            )
        }

        // ── تنبيهات ───────────────────────────────────────────
        if (state.pendingDrawsCount > 0 || state.receivables > 0 || state.payables > 0) {
            SectionHeader("تنبيهات")
            if (state.pendingDrawsCount > 0) {
                LedgerRow(
                    title = "سحوبات بانتظار التوقيع",
                    subtitle = "الإجمالي ${Money.format(state.pendingDrawsTotal)} ر.ي",
                    value = "${state.pendingDrawsCount}",
                    valueColor = t.secondary
                )
            }
            if (state.receivables > 0) {
                LedgerRow("ديون لنا", "مستحقة على الغير", Money.compact(state.receivables), valueColor = Color(0xFF2E9E63))
            }
            if (state.payables > 0) {
                LedgerRow("ديون علينا", "للموردين ورعويين", Money.compact(state.payables), valueColor = Color(0xFFD93036))
            }
        }

        // ── الإدخال السريع ────────────────────────────────────
        SectionHeader("إضافة سريعة", "تُسجَّل فوراً في الدفتر")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction("＋ شراء", Modifier.weight(1f), onClick = { onQuickAdd(QuickAdd.PURCHASE) })
            QuickAction("＋ بيع", Modifier.weight(1f), onClick = { onQuickAdd(QuickAdd.SALE) })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction("＋ مصروف", Modifier.weight(1f), onClick = { onQuickAdd(QuickAdd.EXPENSE) })
            QuickAction("＋ سحب", Modifier.weight(1f), onClick = { onQuickAdd(QuickAdd.DRAW) })
        }

        // ── ملاحظة المحاسب ────────────────────────────────────
        if (state.isClosed) {
            NoteBox("أُقفل يوم اليوم. أي إدخال جديد بعد الإقفال يحتاج مراجعة — استخدم التقارير للمراجعة.")
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "كل البيانات محلية على هذا الجهاز · يعمل بدون إنترنت",
            style = MaterialTheme.typography.labelSmall,
            color = t.muted,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val t = LocalThemeTokens.current
    Box(
        modifier
            .height(46.dp)
            .clickable { onClick() }
            .glassSurface(t, corner = t.smallRadius),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = t.primary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** رسم أعمدة بسيط بلا مكتبات: آخر 7 أيام */
@Composable
private fun WeekBars(state: DashboardState) {
    val t = LocalThemeTokens.current
    val max = (state.last7Days.maxOfOrNull { it.sales } ?: 0L).coerceAtLeast(1)
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(t, corner = t.smallRadius)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.last7Days.forEach { bar ->
                val ratio = (bar.sales.toFloat() / max).coerceIn(0.02f, 1f)
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (bar.sales > 0) {
                        Text(
                            Money.compact(bar.sales),
                            fontSize = 8.sp, color = t.muted, maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight(ratio * 0.82f)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(t.accentBrush)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.last7Days.forEach { bar ->
                Text(
                    bar.label,
                    modifier = Modifier.weight(1f),
                    fontSize = 9.sp,
                    color = t.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
