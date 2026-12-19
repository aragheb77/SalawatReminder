package app.salahreminder.data

import java.security.MessageDigest
import java.util.UUID

/** Parent PIN: light protection against a child leaving Kids mode. Stored as salted SHA-256; not strong security. */
object Pin {
    private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    fun create(pin: String): String { val salt = UUID.randomUUID().toString().take(12); return "$salt:${sha(salt + pin)}" }
    fun verify(pin: String, stored: String?): Boolean {
        if (stored == null) return false
        val (salt, h) = stored.split(":").let { if (it.size == 2) it[0] to it[1] else return false }
        return sha(salt + pin) == h
    }
    fun valid(pin: String) = pin.length == 4 && pin.all { it.isDigit() }
}
