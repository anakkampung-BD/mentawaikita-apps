package com.obill.app.data.remote

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer

/**
 * Jika routing server memakai `api_seller/` / `api_seller_ppob/` (bukan `api/seller/...`),
 * ulang request saat respons terlihat seperti miss-route (HTML / 404).
 *
 * Jika respons pertama sudah JSON API, fallback hanya dipakai bila respons fallback
 * juga JSON dan lebih “berhasil”; HTML 404 tidak menimpa JSON.
 */
class SellerPathFallbackInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val bodyBytes = original.body?.let { body ->
            val buffer = Buffer()
            body.writeTo(buffer)
            buffer.readByteArray()
        }
        val contentType = original.body?.contentType()

        fun buildFor(url: okhttp3.HttpUrl): Request {
            val rb = original.newBuilder().url(url)
            val newBody = if (bodyBytes != null && contentType != null) {
                bodyBytes.toRequestBody(contentType)
            } else {
                null
            }
            return when {
                newBody != null && original.method != "GET" && original.method != "HEAD" ->
                    rb.method(original.method, newBody).build()
                else -> rb.build()
            }
        }

        val primary = chain.proceed(buildFor(original.url))
        if (!shouldRetry(primary)) return primary

        val path = original.url.encodedPath
        val candidates = linkedSetOf<String>()
        when {
            path.contains("api/seller/ppob/") -> {
                candidates += path.replace("api/seller/ppob/", "api_seller_ppob/")
                candidates += path.replace("api/seller/ppob/", "api_seller/ppob/")
            }
            path.contains("api/seller/") -> {
                candidates += path.replace("api/seller/", "api_seller/")
            }
        }

        var best = primary
        for (fallbackPath in candidates) {
            val newUrl = original.url.newBuilder().encodedPath(fallbackPath).build()
            if (newUrl == original.url) continue

            val fallback = chain.proceed(buildFor(newUrl))
            if (isUsableApiResponse(fallback)) {
                if (best !== primary) best.close()
                return fallback
            }
            // Prefer JSON API error over HTML error page.
            if (isJsonResponse(fallback) && !isJsonResponse(best)) {
                best.close()
                best = fallback
            } else {
                fallback.close()
            }
        }
        return best
    }

    private fun shouldRetry(response: Response): Boolean {
        val path = response.request.url.encodedPath
        if (path.contains("api/seller/", ignoreCase = true) && response.code == 404) {
            return true
        }
        if (isHtmlResponse(response)) return true
        return try {
            val peek = response.peekBody(96)
            val prefix = peek.string().trimStart()
            prefix.startsWith("<!") || prefix.startsWith("<html", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    private fun isUsableApiResponse(response: Response): Boolean {
        if (!response.isSuccessful) return false
        return isJsonResponse(response)
    }

    private fun isJsonResponse(response: Response): Boolean {
        val ct = response.header("Content-Type").orEmpty()
        if (ct.contains("application/json", ignoreCase = true)) return true
        return try {
            val peek = response.peekBody(32).string().trimStart()
            peek.startsWith("{") || peek.startsWith("[")
        } catch (_: Exception) {
            false
        }
    }

    private fun isHtmlResponse(response: Response): Boolean {
        val ct = response.header("Content-Type").orEmpty()
        return ct.contains("text/html", ignoreCase = true)
    }
}
