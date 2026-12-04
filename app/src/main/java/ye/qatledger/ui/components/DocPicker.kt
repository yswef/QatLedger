package ye.qatledger.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ye.qatledger.ui.theme.LocalThemeTokens
import java.io.File

/**
 * اختيار صورة مستند (فاتورة/إيصال سحب) وتخزينها داخل مساحة التطبيق.
 * Photo Picker لا يطلب صلاحية تخزين عامة، والمستند يبقى محلياً على الجهاز.
 */
@Composable
fun rememberDocPicker(onPicked: (File) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val target = File(context.filesDir, "attachments/${System.currentTimeMillis()}.jpg")
                        target.parentFile?.mkdirs()
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { input.copyTo(it) }
                        }
                        target
                    }.getOrNull()
                }
                saved?.let(onPicked)
            }
        }
    }
    return { launcher.launch("image/*") }
}

/** فك الصورة بحجم مصغّر لتفادي استهلاك الذاكرة */
private fun decodeThumb(path: String, maxSide: Int = 900): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

/** معاينة مستند مخزَّن محلياً */
@Composable
fun DocThumb(path: String, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null) {
    val t = LocalThemeTokens.current
    val bitmap by produceState<Bitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { decodeThumb(path) }
    }
    Box(modifier.clip(RoundedCornerShape(t.smallRadius)), contentAlignment = Alignment.Center) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "مستند مرفق",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(t.smallRadius))
            )
        } else {
            Text("لا معاينة", style = MaterialTheme.typography.labelSmall, color = t.muted)
        }
        onRemove?.let { remove ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                SecondaryButton("حذف", Modifier.padding(4.dp), onClick = remove)
            }
        }
    }
}
