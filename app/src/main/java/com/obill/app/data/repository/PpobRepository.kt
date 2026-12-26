package com.obill.app.data.repository

import com.obill.app.data.local.FeatureAccessStore
import com.obill.app.data.remote.PpobActionResponse
import com.obill.app.data.remote.PpobBalanceResponse
import com.obill.app.data.remote.PpobCatalogResponse
import com.obill.app.data.remote.PpobCekNamaRequest
import com.obill.app.data.remote.PpobCekNamaResponse
import com.obill.app.data.remote.PpobInquiryRequest
import com.obill.app.data.remote.PpobPayPascaRequest
import com.obill.app.data.remote.PpobProductDto
import com.obill.app.data.remote.PpobSyncProductsCallResult
import com.obill.app.data.remote.PpobSyncProductsRequest
import com.obill.app.data.remote.PpobSyncProductsResponse
import com.obill.app.data.remote.PpobSyncStatusResponse
import com.obill.app.data.remote.PpobTopupRequest
import com.obill.app.data.remote.PpobTransactionDetailResponse
import com.obill.app.data.remote.PpobTransactionDto
import com.obill.app.data.remote.PpobTransactionsResponse
import com.obill.app.data.remote.SellerApi
import com.obill.app.data.remote.SellerFeaturesResponse
import kotlinx.serialization.json.Json
import retrofit2.Response

class PpobApiException(
    message: String,
    val code: String? = null,
) : Exception(message)

class PpobRepository(
    private val api: SellerApi,
    private val json: Json,
    private val featureAccessStore: FeatureAccessStore,
) {

    /**
     * Cek whitelist akses menu PPOB (GET …/ppob/access, fallback …/features).
     * Selalu 200 bila token valid; hasil disimpan ke cache lokal.
     */
    suspend fun refreshPpobAccess(): Result<Boolean> = runCatching {
        val primary = runCatching { parseBody(api.ppobAccess()) }.getOrNull()
        val res = primary ?: parseBody(api.sellerFeatures())
        val enabled = res.resolvePpobAccess()
        featureAccessStore.setPpobAccess(enabled)
        enabled
    }

    /** Saldo deposit Digiflazz (PPOB), bukan saldo seller hotspot. */
    suspend fun balance(): Result<Double> = runCatching {
        val res = parseBody(api.ppobBalance())
        if (!res.success) {
            throw PpobApiException(res.message ?: "Gagal cek saldo PPOB", res.code)
        }
        res.resolvedBalance() ?: error("Saldo PPOB kosong dari server")
    }

    suspend fun syncStatus(): Result<PpobSyncStatusResponse> = runCatching {
        parseBody(api.ppobSyncStatus())
    }

    /** GET sync_products?action=status — termasuk saat busy/cooldown. */
    suspend fun syncProductsStatus(): Result<PpobSyncProductsCallResult> = runCatching {
        parseSyncProductsCall(api.ppobSyncProductsStatus(action = "status"))
    }

    /** POST sync_products {"action":"start"} — body tetap dikembalikan untuk 409/429/400. */
    suspend fun syncProductsStart(): Result<PpobSyncProductsCallResult> = runCatching {
        parseSyncProductsCall(api.ppobSyncProductsStart(PpobSyncProductsRequest(action = "start")))
    }

    suspend fun catalog(
        cmd: String = "prepaid",
        category: String? = null,
        brand: String? = null,
    ): Result<List<PpobProductDto>> = runCatching {
        val res = parseBody(api.ppobCatalog(cmd = cmd, category = category, brand = brand))
        if (!res.success) {
            throw PpobApiException(res.message ?: "Katalog gagal dimuat", res.code)
        }
        res.products
            .filter { it.isActive && it.hasSellPrice && !it.sellPrice.isNullOrZero() }
            .sortedWith(
                compareBy(
                    { it.productBrand ?: it.brand ?: "" },
                    { it.sellPrice ?: 0.0 },
                    { it.productName ?: "" },
                ),
            )
    }

    suspend fun cekNama(
        buyerSkuCode: String,
        customerNo: String,
        productName: String?,
    ): Result<PpobCekNamaResponse> = runCatching {
        val res = parseBody(
            api.ppobCekNama(
                PpobCekNamaRequest(
                    buyerSkuCode = buyerSkuCode,
                    customerNo = customerNo.trim(),
                    productName = productName,
                ),
            ),
        )
        if (!res.success) {
            throw PpobApiException(
                res.message?.takeIf { it.isNotBlank() }
                    ?: res.error?.takeIf { it.isNotBlank() }
                    ?: "Cek nama gagal",
                res.code ?: "NAME_CHECK_FAILED",
            )
        }
        val name = res.customerName?.trim().orEmpty()
        if (name.isBlank()) {
            throw PpobApiException(
                res.message?.takeIf { it.isNotBlank() }
                    ?: "Nama pelanggan kosong dari server. Pastikan ID meter benar dan SKU cek nama Digiflazz aktif.",
                res.code ?: "NAME_CHECK_FAILED",
            )
        }
        res.copy(customerName = name)
    }

    suspend fun topup(
        buyerSkuCode: String,
        customerNo: String,
        productName: String?,
    ): Result<PpobActionResponse> = runCatching {
        val res = parseBody(
            api.ppobTopup(
                PpobTopupRequest(
                    buyerSkuCode = buyerSkuCode,
                    customerNo = customerNo.trim(),
                    productName = productName,
                ),
            ),
        )
        if (!res.success) {
            throw PpobApiException(
                res.message?.takeIf { it.isNotBlank() }
                    ?: res.error?.takeIf { it.isNotBlank() }
                    ?: "Transaksi gagal",
                res.code,
            )
        }
        res
    }

    suspend fun inquiry(
        buyerSkuCode: String,
        customerNo: String,
        productName: String?,
    ): Result<PpobActionResponse> = runCatching {
        val res = parseBody(
            api.ppobInquiry(
                PpobInquiryRequest(
                    buyerSkuCode = buyerSkuCode,
                    customerNo = customerNo.trim(),
                    productName = productName,
                ),
            ),
        )
        if (!res.success) {
            throw PpobApiException(
                res.message?.takeIf { it.isNotBlank() }
                    ?: res.error?.takeIf { it.isNotBlank() }
                    ?: "Inquiry gagal",
                res.code,
            )
        }
        res
    }

    suspend fun payPasca(
        refId: String,
        buyerSkuCode: String,
        customerNo: String,
    ): Result<PpobActionResponse> = runCatching {
        val res = parseBody(
            api.ppobPayPasca(
                PpobPayPascaRequest(
                    refId = refId,
                    buyerSkuCode = buyerSkuCode,
                    customerNo = customerNo.trim(),
                ),
            ),
        )
        if (!res.success) {
            throw PpobApiException(
                res.message?.takeIf { it.isNotBlank() }
                    ?: res.error?.takeIf { it.isNotBlank() }
                    ?: "Pembayaran gagal",
                res.code,
            )
        }
        res
    }

    suspend fun transaction(refId: String): Result<PpobTransactionDto> = runCatching {
        val res = parseBody(api.ppobTransaction(refId))
        if (!res.success) {
            throw PpobApiException(res.message ?: "Transaksi tidak ditemukan", res.code)
        }
        res.transaction ?: error("Data transaksi kosong")
    }

    /**
     * Ambil status transaksi: detail dulu, bila gagal (mis. 500) fallback ke daftar riwayat.
     * App tidak menerima webhook Digiflazz; status final didapat lewat endpoint ini.
     */
    suspend fun transactionStatus(refId: String): Result<PpobTransactionDto> {
        val detail = transaction(refId)
        if (detail.isSuccess) return detail

        val list = transactions(limit = 50, offset = 0)
        val fromList = list.getOrNull()?.transactions?.firstOrNull {
            it.refId.equals(refId, ignoreCase = true)
        }
        if (fromList != null) return Result.success(fromList)
        return detail
    }

    suspend fun transactions(
        limit: Int = 20,
        offset: Int = 0,
        status: String? = null,
    ): Result<PpobTransactionsResponse> = runCatching {
        val res = parseBody(api.ppobTransactions(limit = limit, offset = offset, status = status))
        if (!res.success) {
            throw PpobApiException(res.message ?: "Gagal memuat riwayat", res.code)
        }
        res
    }

    /**
     * Sync produk: 200/409/429/400/503 tetap mengembalikan body JSON bila ada,
     * agar UI bisa baca `code`, `wait_label`, dan `ui.*`.
     */
    private suspend fun parseSyncProductsCall(
        response: Response<PpobSyncProductsResponse>,
    ): PpobSyncProductsCallResult {
        val body = response.body()
        if (body != null) {
            if (body.code.equals("PPOB_ACCESS_DENIED", ignoreCase = true) || response.code() == 403) {
                featureAccessStore.setPpobAccess(false)
                throw PpobApiException(
                    body.message?.takeIf { it.isNotBlank() }
                        ?: "Akses PPOB tidak aktif. Hubungi admin.",
                    "PPOB_ACCESS_DENIED",
                )
            }
            return PpobSyncProductsCallResult(httpCode = response.code(), body = body)
        }

        val raw = response.errorBody()?.string().orEmpty()
        val parsed = runCatching {
            json.decodeFromString(PpobSyncProductsResponse.serializer(), raw)
        }.getOrNull()
        if (parsed != null) {
            if (parsed.code.equals("PPOB_ACCESS_DENIED", ignoreCase = true) || response.code() == 403) {
                featureAccessStore.setPpobAccess(false)
                throw PpobApiException(
                    parsed.message?.takeIf { it.isNotBlank() }
                        ?: "Akses PPOB tidak aktif. Hubungi admin.",
                    "PPOB_ACCESS_DENIED",
                )
            }
            return PpobSyncProductsCallResult(httpCode = response.code(), body = parsed)
        }

        if (response.code() == 403) {
            featureAccessStore.setPpobAccess(false)
            throw PpobApiException("Akses PPOB tidak aktif. Hubungi admin.", "PPOB_ACCESS_DENIED")
        }
        throw PpobApiException(
            when (response.code()) {
                401 -> "Sesi berakhir. Silakan login ulang."
                404 -> "Endpoint sync produk belum tersedia di server."
                503 -> "Layanan Digiflazz belum siap."
                else -> "Gagal sync produk (${response.code()})"
            },
            when (response.code()) {
                401 -> "UNAUTHORIZED"
                404 -> "NOT_FOUND"
                503 -> "DIGIFLAZZ_NOT_READY"
                else -> null
            },
        )
    }

    private suspend inline fun <reified T> parseBody(response: Response<T>): T {
        val body = response.body()
        if (response.isSuccessful && body != null) return body

        val raw = response.errorBody()?.string().orEmpty()
        val parsed = runCatching {
            when (T::class) {
                PpobCatalogResponse::class ->
                    json.decodeFromString(PpobCatalogResponse.serializer(), raw) as T
                PpobActionResponse::class ->
                    json.decodeFromString(PpobActionResponse.serializer(), raw) as T
                PpobTransactionDetailResponse::class ->
                    json.decodeFromString(PpobTransactionDetailResponse.serializer(), raw) as T
                PpobTransactionsResponse::class ->
                    json.decodeFromString(PpobTransactionsResponse.serializer(), raw) as T
                PpobBalanceResponse::class ->
                    json.decodeFromString(PpobBalanceResponse.serializer(), raw) as T
                PpobCekNamaResponse::class ->
                    json.decodeFromString(PpobCekNamaResponse.serializer(), raw) as T
                PpobSyncStatusResponse::class ->
                    json.decodeFromString(PpobSyncStatusResponse.serializer(), raw) as T
                PpobSyncProductsResponse::class ->
                    json.decodeFromString(PpobSyncProductsResponse.serializer(), raw) as T
                SellerFeaturesResponse::class ->
                    json.decodeFromString(SellerFeaturesResponse.serializer(), raw) as T
                else -> null
            }
        }.getOrNull()

        if (parsed != null) {
            val message = when (parsed) {
                is PpobCatalogResponse -> parsed.message
                is PpobActionResponse -> parsed.message ?: parsed.error
                is PpobTransactionDetailResponse -> parsed.message
                is PpobTransactionsResponse -> parsed.message
                is PpobBalanceResponse -> parsed.message
                is PpobCekNamaResponse -> parsed.message ?: parsed.error
                is PpobSyncStatusResponse -> parsed.message
                is PpobSyncProductsResponse -> parsed.message
                is SellerFeaturesResponse -> parsed.message
                else -> null
            }
            val code = when (parsed) {
                is PpobCatalogResponse -> parsed.code
                is PpobActionResponse -> parsed.code
                is PpobTransactionDetailResponse -> parsed.code
                is PpobTransactionsResponse -> parsed.code
                is PpobBalanceResponse -> parsed.code
                is PpobCekNamaResponse -> parsed.code
                is PpobSyncStatusResponse -> parsed.code
                is PpobSyncProductsResponse -> parsed.code
                is SellerFeaturesResponse -> null
                else -> null
            }
            val normalized = message?.trim().orEmpty()
            if (code.equals("PPOB_ACCESS_DENIED", ignoreCase = true) || response.code() == 403) {
                featureAccessStore.setPpobAccess(false)
                throw PpobApiException(
                    normalized.ifBlank { "Akses PPOB tidak aktif. Hubungi admin." },
                    "PPOB_ACCESS_DENIED",
                )
            }
            val isRouteMissing = response.code() == 404 ||
                normalized.equals("Not found", ignoreCase = true) ||
                code.equals("NOT_FOUND", ignoreCase = true) ||
                code.equals("CATALOG_FAILED", ignoreCase = true)
            throw PpobApiException(
                when {
                    isRouteMissing ->
                        "API seller PPOB belum tersedia di server. " +
                            "Endpoint api/seller/ppob/* belum di-deploy (hubungi admin backend)."
                    normalized.isNotBlank() -> normalized
                    else -> "Permintaan gagal (${response.code()})"
                },
                code ?: if (isRouteMissing) "NOT_FOUND" else null,
            )
        }

        if (response.code() == 403) {
            featureAccessStore.setPpobAccess(false)
            throw PpobApiException(
                "Akses PPOB tidak aktif. Hubungi admin.",
                "PPOB_ACCESS_DENIED",
            )
        }

        throw PpobApiException(
            when (response.code()) {
                401 -> "Sesi berakhir. Silakan login ulang."
                404 ->
                    "API seller PPOB belum tersedia di server. " +
                        "Endpoint api/seller/ppob/* belum di-deploy (hubungi admin backend)."
                503 -> "Layanan Digiflazz belum siap."
                else -> "Permintaan gagal (${response.code()})"
            },
            when (response.code()) {
                401 -> "UNAUTHORIZED"
                404 -> "NOT_FOUND"
                503 -> "DIGIFLAZZ_NOT_READY"
                else -> null
            },
        )
    }
}

private fun Double?.isNullOrZero(): Boolean = this == null || this <= 0.0
