package com.focusguard.pro.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("focusguard_secure_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_PIN_HASH = "owner_pin_hash"
        private const val KEY_PIN_SALT = "owner_pin_salt"
        private const val KEY_TAMPER_GUARD = "tamper_guard_enabled"
        private const val KEY_ADMIN_SESSION_UNTIL = "admin_session_until"
        private const val PREFIX_LIMIT = "limit_min_"
        private const val PREFIX_UNLOCK_UNTIL = "unlock_until_"
    }

    fun isPinSet(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun setOwnerPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.getEncoder().encodeToString(saltBytes)
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return hashPin(pin, salt) == savedHash
    }

    private fun hashPin(pin: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun setAppLimitMinutes(packageName: String, minutes: Int) {
        if (minutes <= 0) {
            prefs.edit()
                .remove(PREFIX_LIMIT + packageName)
                .remove(PREFIX_UNLOCK_UNTIL + packageName)
                .apply()
        } else {
            prefs.edit()
                .putInt(PREFIX_LIMIT + packageName, minutes)
                .remove(PREFIX_UNLOCK_UNTIL + packageName)
                .apply()
        }
    }

    fun getAppLimitMinutes(packageName: String): Int {
        return prefs.getInt(PREFIX_LIMIT + packageName, 0)
    }

    fun getAllTimedPackages(): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        for ((k, v) in prefs.all) {
            if (k.startsWith(PREFIX_LIMIT) && v is Int && v > 0) {
                map[k.removePrefix(PREFIX_LIMIT)] = v
            }
        }
        return map
    }

    fun grantExtraTimeMillis(packageName: String, durationMillis: Long) {
        val until = System.currentTimeMillis() + durationMillis
        prefs.edit().putLong(PREFIX_UNLOCK_UNTIL + packageName, until).apply()
    }

    fun isTemporarilyUnlocked(packageName: String): Boolean {
        val until = prefs.getLong(PREFIX_UNLOCK_UNTIL + packageName, 0L)
        return System.currentTimeMillis() < until
    }

    fun isTamperGuardEnabled(): Boolean = prefs.getBoolean(KEY_TAMPER_GUARD, true)

    fun setTamperGuardEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TAMPER_GUARD, enabled).apply()
    }

    fun grantAdminSession(durationMillis: Long = 120_000L) {
        prefs.edit().putLong(KEY_ADMIN_SESSION_UNTIL, System.currentTimeMillis() + durationMillis).apply()
    }

    fun isAdminSessionActive(): Boolean {
        return System.currentTimeMillis() < prefs.getLong(KEY_ADMIN_SESSION_UNTIL, 0L)
    }
}
