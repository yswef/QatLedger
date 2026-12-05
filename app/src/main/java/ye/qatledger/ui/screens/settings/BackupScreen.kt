package ye.qatledger.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ye.qatledger.core.di.AppContainer
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.ui.components.*
import ye.qatledger.ui.theme.LocalThemeTokens
import java.io.File

/**
 * النسخ الاحتياطي المحلي: تصدير ZIP ومشاركته، واستيراد ملف يعيد التحقق من checksum.
 * لا يوجد سحابة ولا إنترنت — المستخدم ينقل الملف بأي وسيلة يريدها.
 */
@Composable
fun BackupScreen(container: AppContainer, onBack: () -> Unit) {
    val t = LocalThemeTokens.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val backups by remember { mutableStateOf(container.backup.listBackups().toList()) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File(context.cacheDir, "import.zip")
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    container.backup.validate(tmp).getOrThrow()
                    // نسخة أمان من الحالة الحالية قبل أي استبدال
                    container.backup.safetyCopy()
                    container.backup.stageRestore(tmp).getOrThrow()
                }
            }
            busy = false
            result.onSuccess { message = "تم استيراد النسخة بنجاح. أعد فتح التطبيق لرؤية البيانات." }
                .onFailure { error = it.message ?: "فشل الاستيراد" }
        }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        SubScreenHeader("النسخ الاحتياطي", "تصدير / استيراد محلي فقط", onBack)
        Column(Modifier.padding(14.dp)) {
            NoteBox("النسخة ملف ZIP واحد يحتوي قاعدة البيانات كاملة. تُشارَك بأي تطبيق (واتساب، بريد، تخزين) — التطبيق نفسه لا يتصل بالإنترنت.")
            Spacer(Modifier.height(12.dp))
            PrimaryButton(if (busy) "جارٍ العمل…" else "إنشاء نسخة ومشاركتها", Modifier.fillMaxWidth(), enabled = !busy) {
                busy = true
                scope.launch {
                    val info = withContext(Dispatchers.IO) { container.backup.export() }
                    busy = false
                    if (info != null) {
                        message = "تم إنشاء ${info.fileName} (${info.bytes / 1024} ك.ب)"
                        scope.launch { container.settings.set(SettingsKeys.LAST_BACKUP, System.currentTimeMillis().toString()) }
                        val file = File(info.path)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة النسخة الاحتياطية"))
                    } else error = "تعذّر إنشاء النسخة"
                }
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton(if (busy) "جارٍ…" else "استيراد نسخة احتياطية", Modifier.fillMaxWidth(), enabled = !busy) {
                importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            }

            error?.let { Spacer(Modifier.height(10.dp)); NoteBox(it, Color(0xFFD93036)) }
            message?.let { Spacer(Modifier.height(10.dp)); NoteBox(it, Color(0xFF2E9E63)) }

            SectionHeader("نسخ محفوظة على الجهاز", "${backups.size}")
            if (backups.isEmpty()) EmptyState("لا نسخ بعد")
            backups.take(8).forEach { f ->
                LedgerRow(
                    title = f.name,
                    subtitle = java.time.Instant.ofEpochMilli(f.lastModified())
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                        + " · ${f.length() / 1024} ك.ب",
                    showChevron = false
                )
            }
            Spacer(Modifier.height(16.dp))
            NoteBox("الاستيراد يستبدل بيانات الحالي بعد التحقق من البصمة، ويحفظ نسخة أمان قبل ذلك. لا يُستورد ملف من مصدر غير موثوق.")
            Spacer(Modifier.height(20.dp))
        }
    }
}
