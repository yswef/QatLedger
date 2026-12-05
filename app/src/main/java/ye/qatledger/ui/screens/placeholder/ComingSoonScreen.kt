package ye.qatledger.ui.screens.placeholder

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * شاشة مؤقتة للمراحل القادمة — تعرض ما ستحتويه الشاشة فعلياً
 * (بدل شاشة فارغة أو زر لا يفعل شيئاً).
 * كل واحدة تُستبدل بشاشتها الحقيقية في المرحلة 1.
 */
@Composable
fun ComingSoonScreen(title: String, icon: String, lines: List<String>) {
    val t = LocalThemeTokens.current
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Text(icon, fontSize = 30.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
                Text("المرحلة 1 — قيد الإنشاء", style = MaterialTheme.typography.labelSmall, color = t.primary)
            }
        }
        Spacer(Modifier.height(16.dp))
        lines.forEach {
            Row(Modifier.padding(bottom = 10.dp)) {
                Text("•", color = t.primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(7.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = t.text)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "الهيكل والثيمات والتنقل وقاعدة البيانات جاهزة ومربوطة فعلاً؛ هذه الشاشة تُستبدل بالنموذج الكامل في المرحلة القادمة.",
            style = MaterialTheme.typography.bodySmall, color = t.muted
        )
    }
}
