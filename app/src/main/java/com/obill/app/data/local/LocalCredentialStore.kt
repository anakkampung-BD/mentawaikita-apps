package com.obill.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.MessageDigest

private val Context.localCredentialDataStore by preferencesDataStore(name = "obill_local_credentials")

/**
 * Menyimpan email + hash password dari login online terakhir yang sukses.
 * Dipakai untuk login offline dengan email/password seller biasa saat API tidak tersedia.
 *
 * Password tidak disimpan plaintext — hanya SHA-256 (pepper + email + password).
 */
class LocalCredentialStore(
    private val context: Context,
) {
    private val emailKey = stringPreferencesKey("cached_email")
    private val passwordHashKey = stringPreferencesKey("cached_password_hash")

    suspend fun saveAfterOnlineLogin(email: String, password: String) {
        val normalized = email.trim().lowercase()
        if (normalized.isEmpty() || password.isEmpty()) return
        context.localCredentialDataStore.edit { prefs ->
            prefs[emailKey] = normalized
            prefs[passwordHashKey] = hashPassword(normalized, password)
        }
    }

    suspend fun matches(email: String, password: String): Boolean {
        val prefs = context.localCredentialDataStore.data.first()
        val storedEmail = prefs[emailKey] ?: return false
        val storedHash = prefs[passwordHashKey] ?: return false
        val normalized = email.trim().lowercase()
        if (!storedEmail.equals(normalized, ignoreCase = true)) return false
        return storedHash == hashPassword(normalized, password)
    }

    suspend fun hasCachedAccount(): Boolean {
        val prefs = context.localCredentialDataStore.data.first()
        return !prefs[emailKey].isNullOrBlank() && !prefs[passwordHashKey].isNullOrBlank()
    }

    suspend fun cachedEmail(): String? =
        context.localCredentialDataStore.data.first()[emailKey]

    suspend fun clear() {
        context.localCredentialDataStore.edit { it.clear() }
    }

    companion object {
        private const val PEPPER = "obill-local-cred-v1"

        fun hashPassword(emailNormalized: String, password: String): String {
            val input = "$PEPPER|$emailNormalized|$password"
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { b -> "%02x".format(b) }
        }
    }
}
