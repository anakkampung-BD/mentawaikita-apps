package com.obill.app.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Checker update versi aplikasi dari endpoint remote.
 *
 * Format response yang didukung:
 * 1) JSON:
 *    { "latest_version":"2.0.2", "force_update":true, "update_url":"https://...",
 *      "release_notes":"• baris 1\n• baris 2" }
 *    atau key alternatif: version / latestVersion / forceUpdate / url / releaseNotes
 * 2) Plain text:
 *    2.0.2
 */
class RemoteAppUpdateRepository(
    private val updateCheckUrl: String,
    private val updateCheckToken: String,
    private val fetchText: suspend (String, Map<String, String>) -> Result<String>,
) : AppUpdateRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun checkLatestRelease(currentVersion: String): Result<AppReleaseInfo?> {
        if (updateCheckUrl.isBlank()) return Result.success(null)

        val headers = buildMap {
            if (updateCheckToken.isNotBlank()) {
                val isGithub = updateCheckUrl.contains("github", ignoreCase = true) ||
                    updateCheckUrl.contains("raw.githubusercontent.com", ignoreCase = true)
                when {
                    // Jangan kirim token GitLab/PAT lain ke GitHub — GitHub membalas 404.
                    isGithub && (
                        updateCheckToken.startsWith("ghp_") ||
                            updateCheckToken.startsWith("github_pat_") ||
                            updateCheckToken.startsWith("gho_")
                        ) -> put("Authorization", "Bearer $updateCheckToken")
                    !isGithub -> put("PRIVATE-TOKEN", updateCheckToken)
                    else -> {
                        // Repo GitHub publik: tanpa Authorization.
                    }
                }
            }
        }
        return fetchText(updateCheckUrl, headers).mapCatching { body ->
            if (body.isBlank()) return@mapCatching null

            val parsed = parseAsJson(body) ?: parseAsPlainText(body)
            val latestRaw = parsed?.latestVersion ?: return@mapCatching null
            val latest = latestRaw.trim()
            val current = currentVersion.trim()

            // Jika versi sama persis dengan versi di repository, kembalikan info untuk UI.
            if (latest == current) {
                return@mapCatching AppReleaseInfo(
                    latestVersion = latest,
                    forceUpdate = false,
                    updateUrl = parsed.updateUrl ?: fallbackRepoApkUrl(),
                    releaseNotes = parsed.releaseNotes,
                )
            }

            if (!isNewerVersion(latest, current)) {
                null
            } else {
                // Jika field force_update tidak ada, default wajib update.
                AppReleaseInfo(
                    latestVersion = latest,
                    forceUpdate = parsed.forceUpdate,
                    updateUrl = parsed.updateUrl ?: fallbackRepoApkUrl(),
                    releaseNotes = parsed.releaseNotes,
                )
            }
        }
    }

    private data class Parsed(
        val latestVersion: String,
        val forceUpdate: Boolean,
        val updateUrl: String?,
        val releaseNotes: String? = null,
    )

    private fun parseAsJson(body: String): Parsed? = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val latest = root.string("latest_version")
            ?: root.string("latestVersion")
            ?: root.string("version")
            ?: return null

        val force = root.bool("force_update")
            ?: root.bool("forceUpdate")
            ?: true

        val url = root.string("update_url")
            ?: root.string("updateUrl")
            ?: root.string("url")

        val notes = root.string("release_notes")
            ?: root.string("releaseNotes")
            ?: root.string("changelog")

        Parsed(
            latestVersion = latest,
            forceUpdate = force,
            updateUrl = url,
            releaseNotes = notes,
        )
    }.getOrNull()

    private fun parseAsPlainText(body: String): Parsed? {
        val latest = body.lineSequence().firstOrNull()?.trim().orEmpty()
        if (latest.isBlank() || latest.startsWith("{") || latest.startsWith("[")) return null
        if (!latest.any { it.isDigit() }) return null
        return Parsed(latestVersion = latest, forceUpdate = true, updateUrl = null, releaseNotes = null)
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.bool(key: String): Boolean? =
        this[key]?.jsonPrimitive?.booleanOrNull

    /**
     * Fallback URL download APK jika response update tidak mengirim update_url.
     * Mendukung GitHub raw dan GitLab repository files API.
     */
    private fun fallbackRepoApkUrl(): String? {
        val source = updateCheckUrl.trim()
        if (source.isBlank()) return null

        val replaced = when {
            source.contains("updates/latest-version.txt") ->
                source.replace("updates/latest-version.txt", "updates/app-release.apk")
            source.contains("updates%2Flatest-version.txt") ->
                source.replace("updates%2Flatest-version.txt", "updates%2Fapp-release.apk")
            else -> return null
        }

        return appendAuthQuery(replaced, updateCheckToken)
    }

    private fun appendAuthQuery(url: String, token: String): String {
        if (token.isBlank()) return url
        // GitHub raw biasanya cukup header Authorization; query token tidak dipakai.
        if (url.contains("github", ignoreCase = true) ||
            url.contains("raw.githubusercontent.com", ignoreCase = true)
        ) {
            return url
        }
        if (url.contains("private_token=")) return url
        val separator = if (url.contains("?")) "&" else "?"
        return "$url${separator}private_token=$token"
    }
}

