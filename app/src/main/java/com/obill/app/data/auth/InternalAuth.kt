package com.obill.app.data.auth

/**
 * Kredensial login internal (mode lokal) saat API server tidak tersedia.
 *
 * User: [EMAIL]
 * Password: [PASSWORD]
 */
object InternalAuth {
    const val EMAIL = "internal@obill.local"
    const val PASSWORD = "Obill#Local2024"

    /** Token lokal yang disimpan di DataStore; bukan JWT dari server. */
    const val OFFLINE_TOKEN = "obill-offline-internal-v1"

    fun matches(email: String, password: String): Boolean {
        val e = email.trim()
        return e.equals(EMAIL, ignoreCase = true) && password == PASSWORD
    }

    fun isOfflineToken(token: String?): Boolean =
        token == OFFLINE_TOKEN
}
