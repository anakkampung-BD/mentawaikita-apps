package com.obill.app.data.repository

import com.obill.app.TokenHolder
import com.obill.app.data.auth.InternalAuth
import com.obill.app.data.local.FeatureAccessStore
import com.obill.app.data.local.LocalCredentialStore
import com.obill.app.data.local.TokenStore
import com.obill.app.data.remote.LoginRequest
import com.obill.app.data.remote.SellerApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AuthRepository(
    private val api: SellerApi,
    private val tokenStore: TokenStore,
    private val tokenHolder: TokenHolder,
    private val localCredentialStore: LocalCredentialStore,
    private val featureAccessStore: FeatureAccessStore,
) {
    val ppobAccess: Flow<Boolean> = featureAccessStore.ppobAccess

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        val emailTrim = email.trim()

        val remote = runCatching {
            val res = api.login(LoginRequest(email = emailTrim, password = password))
            if (!res.success) {
                error(res.message ?: "Login gagal")
            }
            val token = res.token ?: error("Token tidak ada")
            token to res.resolvePpobAccess()
        }

        remote.fold(
            onSuccess = { (token, ppobEnabled) ->
                tokenStore.setToken(token)
                tokenHolder.token = token
                featureAccessStore.setPpobAccess(ppobEnabled)
                // Simpan untuk login offline berikutnya (email + hash password).
                localCredentialStore.saveAfterOnlineLogin(emailTrim, password)
            },
            onFailure = { e ->
                // API gagal → izinkan login lokal jika:
                // 1) kredensial seller yang pernah sukses online, atau
                // 2) akun internal bawaan.
                val localOk = localCredentialStore.matches(emailTrim, password) ||
                    InternalAuth.matches(emailTrim, password)
                if (localOk) {
                    tokenStore.setToken(InternalAuth.OFFLINE_TOKEN)
                    tokenHolder.token = InternalAuth.OFFLINE_TOKEN
                    // Offline: jangan tampilkan PPOB (butuh API Digiflazz).
                    featureAccessStore.setPpobAccess(false)
                } else {
                    val hasCached = localCredentialStore.hasCachedAccount()
                    if (hasCached) {
                        error(
                            e.message?.takeIf { it.isNotBlank() }
                                ?: "Login gagal. Jika offline, gunakan email & password yang sama seperti saat login online terakhir.",
                        )
                    } else {
                        throw e
                    }
                }
            },
        )
    }

    suspend fun logout(): Result<Unit> = runCatching {
        if (!InternalAuth.isOfflineToken(tokenHolder.token)) {
            runCatching { api.logout() }
        }
        tokenStore.clearToken()
        tokenHolder.token = null
        featureAccessStore.clear()
        // Cache kredensial tetap dipertahankan agar bisa login offline lagi.
    }

    suspend fun hydrateTokenHolder() {
        tokenHolder.token = tokenStore.token.first()
    }

    suspend fun clearSessionLocalOnly() {
        tokenStore.clearToken()
        tokenHolder.token = null
        featureAccessStore.clear()
    }

    suspend fun isOfflineSession(): Boolean =
        InternalAuth.isOfflineToken(tokenStore.token.first())

    suspend fun cachedLoginEmail(): String? = localCredentialStore.cachedEmail()

    /** Perbarui hash password lokal setelah ganti password online sukses. */
    suspend fun updateCachedPassword(newPassword: String) {
        val email = localCredentialStore.cachedEmail() ?: return
        localCredentialStore.saveAfterOnlineLogin(email, newPassword)
    }
}
