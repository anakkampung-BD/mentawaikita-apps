package com.obill.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class PpobProductDto(
    @SerialName("buyer_sku_code") val buyerSkuCode: String,
    @SerialName("product_name") val productName: String? = null,
    val category: String? = null,
    val brand: String? = null,
    val type: String? = null,
    @SerialName("product_kind") val productKind: String? = null,
    @SerialName("product_category") val productCategory: String? = null,
    @SerialName("product_brand") val productBrand: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("sell_price")
    val sellPrice: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val komisi: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val margin: Double? = null,
    @SerialName("has_sell_price") val hasSellPrice: Boolean = false,
    @SerialName("is_active") val isActive: Boolean = true,
    /** Wajib cek nama sebelum topup (PLN / DANA). */
    @SerialName("needs_name_check") val needsNameCheck: Boolean = false,
    @SerialName("name_check_type") val nameCheckType: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("name_check_fee")
    val nameCheckFee: Double? = null,
    @SerialName("name_check_label") val nameCheckLabel: String? = null,
)

@Serializable
data class PpobCatalogResponse(
    val success: Boolean = false,
    val cmd: String? = null,
    val products: List<PpobProductDto> = emptyList(),
    @SerialName("product_count") val productCount: Int? = null,
    @SerialName("synced_at") val syncedAt: String? = null,
    val stale: Boolean = false,
    val message: String? = null,
    val code: String? = null,
)

@Serializable
data class PpobSyncStatusResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    @SerialName("synced_at") val syncedAt: String? = null,
    @SerialName("last_sync_at") val lastSyncAt: String? = null,
    val stale: Boolean = false,
    @SerialName("can_sync") val canSync: Boolean? = null,
    @SerialName("wait_label") val waitLabel: String? = null,
    @SerialName("wait_seconds") val waitSeconds: Int? = null,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int? = null,
    @SerialName("retry_after") val retryAfter: Int? = null,
    val busy: Boolean = false,
    val job: PpobSyncProductsJobDto? = null,
    val ui: PpobSyncProductsUiDto? = null,
) {
    fun resolvedLastSync(): String? = lastSyncAt?.takeIf { it.isNotBlank() }
        ?: syncedAt?.takeIf { it.isNotBlank() }

    fun resolvedWaitSeconds(): Int? =
        resolvePpobSyncWaitSeconds(waitSeconds, cooldownSeconds, retryAfter, waitLabel)
}

/** UI hints dari endpoint sync produk. */
@Serializable
data class PpobSyncProductsUiDto(
    @SerialName("toast_type") val toastType: String? = null,
    @SerialName("reload_catalog") val reloadCatalog: Boolean = false,
    @SerialName("poll_status") val pollStatus: Boolean = false,
)

@Serializable
data class PpobSyncProductsJobDto(
    val id: String? = null,
    val status: String? = null,
    val progress: Int? = null,
    val message: String? = null,
)

@Serializable
data class PpobSyncProductsRequest(
    val action: String = "start",
)

/** Respons GET/POST /api/seller/ppob/sync_products. */
@Serializable
data class PpobSyncProductsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    @SerialName("can_sync") val canSync: Boolean? = null,
    @SerialName("wait_label") val waitLabel: String? = null,
    @SerialName("wait_seconds") val waitSeconds: Int? = null,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int? = null,
    @SerialName("retry_after") val retryAfter: Int? = null,
    val busy: Boolean = false,
    val job: PpobSyncProductsJobDto? = null,
    @SerialName("last_sync_at") val lastSyncAt: String? = null,
    @SerialName("synced_at") val syncedAt: String? = null,
    val stale: Boolean = false,
    val ui: PpobSyncProductsUiDto? = null,
) {
    fun resolvedLastSync(): String? = lastSyncAt?.takeIf { it.isNotBlank() }
        ?: syncedAt?.takeIf { it.isNotBlank() }

    fun resolvedWaitSeconds(): Int? =
        resolvePpobSyncWaitSeconds(waitSeconds, cooldownSeconds, retryAfter, waitLabel)

    fun shouldReloadCatalog(): Boolean =
        ui?.reloadCatalog == true || code.equals("SYNC_DONE", ignoreCase = true)

    fun shouldPollStatus(): Boolean =
        ui?.pollStatus == true ||
            busy ||
            code.equals("SYNC_BUSY", ignoreCase = true)

    fun resolvedToastType(): String =
        ui?.toastType?.takeIf { it.isNotBlank() }
            ?: when (code?.uppercase()) {
                "SYNC_DONE" -> "success"
                "SYNC_COOLDOWN" -> "warning"
                "SYNC_BUSY" -> "info"
                else -> "error"
            }
}

fun resolvePpobSyncWaitSeconds(
    waitSeconds: Int?,
    cooldownSeconds: Int?,
    retryAfter: Int?,
    waitLabel: String?,
): Int? {
    val fromField = listOfNotNull(waitSeconds, cooldownSeconds, retryAfter)
        .firstOrNull { it > 0 }
    if (fromField != null) return fromField
    return parseSecondsFromWaitLabel(waitLabel)
}

/** Ambil angka detik dari teks seperti "Tunggu 45 detik" / "cooldown 1 menit". */
fun parseSecondsFromWaitLabel(label: String?): Int? {
    if (label.isNullOrBlank()) return null
    val lower = label.lowercase()
    val minuteMatch = Regex("""(\d+)\s*(menit|minute|min)\b""").find(lower)
    if (minuteMatch != null) {
        val m = minuteMatch.groupValues[1].toIntOrNull() ?: return null
        return (m * 60).coerceAtLeast(1)
    }
    val secMatch = Regex("""(\d+)\s*(detik|second|sec|s)\b""").find(lower)
        ?: Regex("""(\d+)""").find(lower)
    return secMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
}

fun formatSyncCountdownLabel(remainingSec: Int): String {
    val sec = remainingSec.coerceAtLeast(0)
    val m = sec / 60
    val s = sec % 60
    return if (m > 0) {
        "Tunggu %d:%02d lagi".format(m, s)
    } else {
        "Tunggu $sec detik lagi"
    }
}

/** Hasil panggilan sync termasuk HTTP status (409/429 tetap membawa body). */
data class PpobSyncProductsCallResult(
    val httpCode: Int,
    val body: PpobSyncProductsResponse,
)

/** Respons GET /api/seller/ppob/balance — saldo deposit Digiflazz. */
@Serializable
data class PpobBalanceResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val balance: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deposit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val saldo: Double? = null,
    val data: PpobBalanceDataDto? = null,
) {
    fun resolvedBalance(): Double? =
        balance
            ?: deposit
            ?: saldo
            ?: data?.balance
            ?: data?.deposit
            ?: data?.saldo
}

@Serializable
data class PpobBalanceDataDto(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val balance: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deposit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val saldo: Double? = null,
)

@Serializable
data class PpobCekNamaRequest(
    @SerialName("buyer_sku_code") val buyerSkuCode: String,
    @SerialName("customer_no") val customerNo: String,
    @SerialName("product_name") val productName: String? = null,
)

@Serializable
data class PpobCekNamaResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    val error: String? = null,
    @SerialName("ref_id") val refId: String? = null,
    @SerialName("customer_name") val customerName: String? = null,
    @SerialName("customer_no") val customerNo: String? = null,
    @SerialName("name_check_type") val nameCheckType: String? = null,
    @SerialName("name_check_sku") val nameCheckSku: String? = null,
    @SerialName("name_check_label") val nameCheckLabel: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("name_check_fee")
    val nameCheckFee: Double? = null,
    @SerialName("product_sku") val productSku: String? = null,
)

@Serializable
data class PpobTopupRequest(
    @SerialName("buyer_sku_code") val buyerSkuCode: String,
    @SerialName("customer_no") val customerNo: String,
    @SerialName("product_name") val productName: String? = null,
)

@Serializable
data class PpobInquiryRequest(
    @SerialName("buyer_sku_code") val buyerSkuCode: String,
    @SerialName("customer_no") val customerNo: String,
    @SerialName("product_name") val productName: String? = null,
)

@Serializable
data class PpobPayPascaRequest(
    @SerialName("ref_id") val refId: String,
    @SerialName("buyer_sku_code") val buyerSkuCode: String,
    @SerialName("customer_no") val customerNo: String,
)

@Serializable
data class PpobTransactionDto(
    @SerialName("ref_id") val refId: String? = null,
    @SerialName("trx_type") val trxType: String? = null,
    @SerialName("buyer_sku_code") val buyerSkuCode: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_kind") val productKind: String? = null,
    @SerialName("product_category") val productCategory: String? = null,
    @SerialName("product_brand") val productBrand: String? = null,
    @SerialName("customer_no") val customerNo: String? = null,
    val status: String? = null,
    @SerialName("is_success") val isSuccess: Boolean = false,
    val rc: String? = null,
    val message: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amount: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("sell_price")
    val sellPrice: Double? = null,
    /** Nominal referensi Digiflazz (bukan potongan saldo seller). */
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("display_amount")
    val displayAmount: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val komisi: Double? = null,
    val sn: String? = null,
    val token: String? = null,
    val source: String? = null,
    @SerialName("buyer_phone") val buyerPhone: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    @SerialName("seller_id")
    val sellerId: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("wa_notified") val waNotified: Boolean = false,
    @SerialName("push_notified") val pushNotified: Boolean = false,
) {
    fun isPlnKind(): Boolean =
        productKind.orEmpty().contains("pln", ignoreCase = true) ||
            productCategory.orEmpty().contains("pln", ignoreCase = true)

    /**
     * Token listrik: `token` dulu, fallback `sn`.
     * Hanya nomor token; bagian setelah `/` (mis. `/OYIM/R1/...`) dibuang.
     */
    fun resolvedToken(): String? {
        val raw = token?.takeIf { it.isNotBlank() } ?: sn?.takeIf { it.isNotBlank() } ?: return null
        return raw.substringBefore('/').trim().takeIf { it.isNotBlank() }
    }

    /** Harga jual PPOB (bukan potongan saldo hotspot). */
    fun resolvedSellPrice(): Double? = sellPrice
}

@Serializable
data class PpobSaldoDeltaDto(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val before: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val after: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val deducted: Double? = null,
)

@Serializable
data class PpobNotificationChannelDto(
    val sent: Boolean = false,
    val message: String? = null,
)

@Serializable
data class PpobNotificationsDto(
    val whatsapp: PpobNotificationChannelDto? = null,
    val push: PpobNotificationChannelDto? = null,
)

@Serializable
data class PpobFailoverDto(
    val used: Boolean = false,
    @SerialName("requested_sku") val requestedSku: String? = null,
    @SerialName("final_sku") val finalSku: String? = null,
    val attempts: Int? = null,
)

@Serializable
data class PpobActionResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    val error: String? = null,
    @SerialName("ref_id") val refId: String? = null,
    val transaction: PpobTransactionDto? = null,
    val saldo: PpobSaldoDeltaDto? = null,
    val inquiry: JsonObject? = null,
    val notifications: PpobNotificationsDto? = null,
    val failover: PpobFailoverDto? = null,
)

@Serializable
data class PpobTransactionDetailResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    val transaction: PpobTransactionDto? = null,
)

@Serializable
data class PpobTransactionsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val code: String? = null,
    val transactions: List<PpobTransactionDto> = emptyList(),
    val count: Int = 0,
    val limit: Int = 50,
    val offset: Int = 0,
)
