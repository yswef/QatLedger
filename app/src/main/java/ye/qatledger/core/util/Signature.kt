package ye.qatledger.core.util

import java.security.MessageDigest

/**
 * بصمة التوقيع الإلكتروني: SHA-256 على (معرّف السحب + الشريك + المبلغ + الوقت + التوقيع السابق).
 * تربط التوقيع ببياناته فلا يمكن نسخه على عملية أخرى، وتُخزَّن مع السحب وأيضاً في سجل التدقيق.
 */
object Signature {

    fun hash(drawId: Long, partnerId: Long, amount: Long, at: Long, previous: String?): String {
        val payload = "draw:$drawId|partner:$partnerId|amount:$amount|at:$at|prev:${previous ?: "-"}"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun short(hash: String?): String = hash?.take(12)?.uppercase() ?: "—"
}
