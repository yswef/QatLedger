package ye.qatledger.ui.screens.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import ye.qatledger.data.security.PinManager
import ye.qatledger.data.security.showBiometricPrompt
import ye.qatledger.ui.theme.LocalThemeTokens

/**
 * شاشة القفل: PIN (4–6 أرقام) + بصمة إن كانت متاحة.
 * تظهر قبل التطبيق فقط إذا كان القفل مفعّلاً من الإعدادات.
 */
@Composable
fun LockScreen(
    pinManager: PinManager,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    val t = LocalThemeTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val biometricsOk = remember { PinManager.biometricAvailable(context) }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🌿", fontSize = 44.sp)
        Spacer(Modifier.height(8.dp))
        Text("دفتر القات", style = MaterialTheme.typography.headlineSmall, color = t.text, fontWeight = FontWeight.Bold)
        Text("أدخل رمز الدخول", style = MaterialTheme.typography.bodyMedium, color = t.muted)
        Spacer(Modifier.height(20.dp))

        // نقاط الرمز
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(6) { i ->
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i < pin.length) t.primary else t.border.copy(alpha = 0.5f))
                )
            }
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Color(0xFFD93036), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))

        // لوحة أرقام
        val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✓"))
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.size(64.dp).clip(CircleShape)
                            .background(
                                when (key) {
                                    "✓" -> t.primary
                                    else -> t.surface.copy(alpha = 0.7f)
                                }
                            )
                            .clickable {
                                when (key) {
                                    "⌫" -> pin = pin.dropLast(1)
                                    "✓" -> {
                                        scope.launch {
                                            if (pinManager.verifyPin(pin)) onUnlocked()
                                            else { error = "رمز غير صحيح"; pin = "" }
                                        }
                                    }
                                    else -> if (pin.length < 6) pin += key
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            key,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (key == "✓") t.onPrimary else t.text,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "الرمز الافتراضي 0000 — غيّره من الإعدادات ← قفل الدخول",
            style = MaterialTheme.typography.labelSmall, color = t.muted, textAlign = TextAlign.Center
        )

        if (biometricEnabled && biometricsOk) {
            Spacer(Modifier.height(14.dp))
            Text(
                "استخدم البصمة",
                color = t.primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(t.smallRadius))
                    .clickable {
                        (context as? FragmentActivity)?.let { act ->
                            showBiometricPrompt(
                                activity = act,
                                title = "دخول دفتر القات",
                                subtitle = "ضع إصبعك للدخول",
                                onSuccess = onUnlocked,
                                onError = { error = it }
                            )
                        }
                    }
                    .padding(10.dp)
            )
        }
    }
}
