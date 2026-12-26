package com.obill.app.data.mikrotik

import com.obill.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.legrange.mikrotik.ApiConnection
import javax.net.SocketFactory

data class MikroTikHotspotProfile(
    val name: String,
    val rateLimit: String? = null,
    val sessionTimeout: String? = null,
)

data class MikroTikHotspotUser(
    val name: String,
    val profile: String? = null,
    val disabled: Boolean = false,
    val comment: String? = null,
)

data class MikroTikHotspotActive(
    val user: String,
    val address: String? = null,
    val uptime: String? = null,
)

data class MikroTikHotspotInsight(
    val routerIdentity: String?,
    val totalUsers: Int,
    val enabledUsers: Int,
    val disabledUsers: Int,
    val activeSessions: Int,
    val usersByProfile: Map<String, Int>,
)

/**
 * Profil internal/sistem yang tidak ditampilkan di wizard jual maupun insight dashboard.
 */
object HiddenHotspotProfiles {
    private val names = setOf(
        "default",
        "node-keeper",
        "paket seller",
        "teknisi",
    )

    fun isHidden(profileName: String?): Boolean {
        val key = profileName?.trim()?.lowercase().orEmpty()
        return key.isNotEmpty() && key in names
    }
}

/**
 * Klien API RouterOS untuk transaksi hotspot lokal saat server OBill tidak tersedia.
 * Default: [BuildConfig.MIKROTIK_HOST]:[BuildConfig.MIKROTIK_PORT]
 */
class MikroTikHotspotClient(
    private val host: String = BuildConfig.MIKROTIK_HOST,
    private val port: Int = BuildConfig.MIKROTIK_PORT,
    private val user: String = BuildConfig.MIKROTIK_USER,
    private val password: String = BuildConfig.MIKROTIK_PASSWORD,
    private val connectTimeoutMs: Int = 8_000,
) {

    suspend fun canConnect(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { }
        }.isSuccess
    }

    suspend fun listHotspotProfiles(): Result<List<MikroTikHotspotProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withConnection { con ->
                    val rows = con.execute("/ip/hotspot/user/profile/print")
                    rows.mapNotNull { row ->
                        val name = row["name"]?.trim().orEmpty()
                        if (name.isEmpty() || HiddenHotspotProfiles.isHidden(name)) return@mapNotNull null
                        MikroTikHotspotProfile(
                            name = name,
                            rateLimit = row["rate-limit"],
                            sessionTimeout = row["session-timeout"],
                        )
                    }.sortedBy { it.name.lowercase() }
                }
            }
        }

    suspend fun createHotspotUser(
        username: String,
        password: String,
        profileName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { con ->
                val cmd = buildString {
                    append("/ip/hotspot/user/add")
                    append(" name=").append(escapeAttr(username))
                    append(" password=").append(escapeAttr(password))
                    append(" profile=").append(escapeAttr(profileName))
                }
                con.execute(cmd)
                Unit
            }
        }
    }

    suspend fun routerIdentity(): String? = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { con ->
                con.execute("/system/identity/print").firstOrNull()?.get("name")
            }
        }.getOrNull()
    }

    suspend fun listHotspotUsers(): Result<List<MikroTikHotspotUser>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withConnection { con ->
                    con.execute("/ip/hotspot/user/print").mapNotNull { row ->
                        val name = row["name"]?.trim().orEmpty()
                        if (name.isEmpty()) return@mapNotNull null
                        val disabled = row["disabled"]?.equals("true", ignoreCase = true) == true
                        MikroTikHotspotUser(
                            name = name,
                            profile = row["profile"],
                            disabled = disabled,
                            comment = row["comment"],
                        )
                    }
                }
            }
        }

    suspend fun listHotspotActive(): Result<List<MikroTikHotspotActive>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withConnection { con ->
                    con.execute("/ip/hotspot/active/print").mapNotNull { row ->
                        val user = row["user"]?.trim().orEmpty()
                        if (user.isEmpty()) return@mapNotNull null
                        MikroTikHotspotActive(
                            user = user,
                            address = row["address"],
                            uptime = row["uptime"],
                        )
                    }
                }
            }
        }

    suspend fun hotspotInsight(): Result<MikroTikHotspotInsight> = withContext(Dispatchers.IO) {
        runCatching {
            withConnection { con ->
                val identity = con.execute("/system/identity/print").firstOrNull()?.get("name")
                val users = con.execute("/ip/hotspot/user/print").mapNotNull { row ->
                    val name = row["name"]?.trim().orEmpty()
                    if (name.isEmpty()) return@mapNotNull null
                    val disabled = row["disabled"]?.equals("true", ignoreCase = true) == true
                    MikroTikHotspotUser(
                        name = name,
                        profile = row["profile"],
                        disabled = disabled,
                    )
                }.filter { user ->
                    val profile = user.profile?.trim().orEmpty()
                    // Tanpa profil = user default MikroTik — jangan tampilkan di insight.
                    profile.isNotEmpty() && !HiddenHotspotProfiles.isHidden(profile)
                }
                val active = runCatching {
                    con.execute("/ip/hotspot/active/print")
                }.getOrDefault(emptyList())
                val byProfile = users
                    .groupBy { it.profile!!.trim() }
                    .filterKeys { !HiddenHotspotProfiles.isHidden(it) }
                    .mapValues { it.value.size }
                    .toSortedMap()
                MikroTikHotspotInsight(
                    routerIdentity = identity,
                    totalUsers = users.size,
                    enabledUsers = users.count { !it.disabled },
                    disabledUsers = users.count { it.disabled },
                    activeSessions = active.size,
                    usersByProfile = byProfile,
                )
            }
        }
    }

    private fun <T> withConnection(block: (ApiConnection) -> T): T {
        val con: ApiConnection = ApiConnection.connect(
            SocketFactory.getDefault(),
            host,
            port,
            connectTimeoutMs,
        )
        try {
            con.login(user, password)
            return block(con)
        } finally {
            runCatching { con.close() }
        }
    }

    /** Hindari spasi/karakter khusus merusak perintah API. */
    private fun escapeAttr(value: String): String {
        val v = value.trim()
        return if (v.any { it.isWhitespace() || it == '=' || it == '"' }) {
            "\"${v.replace("\"", "\\\"")}\""
        } else {
            v
        }
    }
}
