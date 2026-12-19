package com.fazilsiyad.moneymanager.util

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Stores the Rolling tab's PIN as a salted SHA-256 hash in private app storage.
 * After 5 wrong tries the keypad is blocked for 30 seconds.
 */
object PinStore {
    const val PIN_LENGTH = 4
    private const val MAX_TRIES = 5
    private const val LOCKOUT_MS = 30_000L

    private fun prefs(context: Context) = context.getSharedPreferences("security", Context.MODE_PRIVATE)

    fun isSet(context: Context): Boolean = prefs(context).contains("pin_hash")

    fun set(context: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        prefs(context).edit()
            .putString("pin_salt", salt)
            .putString("pin_hash", hash(salt, pin))
            .putInt("fails", 0)
            .apply()
    }

    fun check(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val ok = hash(p.getString("pin_salt", "") ?: "", pin) == p.getString("pin_hash", null)
        p.edit()
            .putInt("fails", if (ok) 0 else p.getInt("fails", 0) + 1)
            .putLong("last_fail", if (ok) 0L else System.currentTimeMillis())
            .apply()
        return ok
    }

    /** Seconds left before another try is allowed; 0 when not locked out. */
    fun lockedOutSeconds(context: Context): Int {
        val p = prefs(context)
        if (p.getInt("fails", 0) < MAX_TRIES) return 0
        val left = LOCKOUT_MS - (System.currentTimeMillis() - p.getLong("last_fail", 0L))
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
