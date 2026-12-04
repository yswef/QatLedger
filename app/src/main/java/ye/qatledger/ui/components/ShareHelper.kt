package ye.qatledger.ui.components

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import ye.qatledger.core.di.AppContainer

/**
 * مشاركة نصية عبر أي تطبيق على الجهاز (واتساب، رسائل…).
 * لا يوجد إنترنت مطلوب — التطبيق يمرّر النص فقط للنظام.
 */
object ShareHelper {
    fun share(context: android.content.Context, text: String, subject: String = "تقرير دفتر القات") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة عبر").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** نسخة داخل Compose تعرف السياق تلقائياً */
@Composable
fun rememberShare(): (String, String) -> Unit {
    val context = LocalContext.current
    return { text, subject -> ShareHelper.share(context, text, subject) }
}
