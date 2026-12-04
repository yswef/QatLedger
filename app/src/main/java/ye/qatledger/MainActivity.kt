package ye.qatledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import ye.qatledger.ui.QatAppShell

/**
 * نشاط واحد، Compose بالكامل، اتجاه RTL إجباري بغض النظر عن لغة الجهاز
 * (التطبيق عربي بالكامل والواجهات مُصمّمة للعربية).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(Modifier.fillMaxSize()) {
                    QatAppShell((application as QatApp).container)
                }
            }
        }
    }
}
