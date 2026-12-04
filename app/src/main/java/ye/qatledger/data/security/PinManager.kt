package ye.qatledger.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom
import ye.qatledger.data.repository.SettingsKeys
import ye.qatledger.data.repository.SettingsRepository

/**
 * قفل الدخول:
 *  • PIN يُخزَّن كبصمة SHA-256 مع salt عشوائي (لا يُخزَّن الرقم نفسه).
 *  • البصمة عبر BiometricPrompt — تعمل إذا كان الجهاز يدعم بصمة مسجّلة.
 *  • ملاحظة صادقة: بصمة أندرويد تقفل الوصول، لكنها ليست توقيعاً تشفيرياً
 *    ملزماً قانونياً (هذا خارج قدرة تطبيق غير بنكي) — التوقيع الملزم داخل التطبيق
 *    هو توقيع الشريك على السحوبات والعقد.
 */
class PinManager(
    private val context: Context,
    private val settings: SettingsRepository
) {

    fun isPinEnabled(): Boolean = false // تُقرأ من التدفق في الواجهة

    suspend fun setPin(pin: String): Boolean {
        if (pin.length < 4) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hash = hash(pin, salt)
        settings.set(SettingsKeys.PIN_HASH, "$saltHex:$hash")
        settings.set(SettingsKeys.PIN_ENABLED, "true")
        return true
    }

    suspend fun verifyPin(pin: String): Boolean {
        val stored = settings.get(SettingsKeys.PIN_HASH) ?: return false
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = parts[0].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return hash(pin, salt) == parts[1]
    }

    suspend fun disablePin() {
        settings.set(SettingsKeys.PIN_ENABLED, "false")
        settings.set(SettingsKeys.PIN_HASH, "")
    }

    private fun hash(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray())
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        /** هل الجهاز يدعم بصمة مسجّلة؟ */
        fun biometricAvailable(context: Context): Boolean {
            val manager = BiometricManager.from(context)
            return manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            ) == BiometricManager.BIOMETRIC_SUCCESS
        }
    }
}

/** غلاف رقيق حول BiometricPrompt لاستخدامه من Compose */
fun showBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity, executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError(errString.toString())
            override fun onAuthenticationFailed() { /* المحاولة فشلت — يمكن إعادة المحاولة */ }
        }
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("إلغاء")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
    )
}
