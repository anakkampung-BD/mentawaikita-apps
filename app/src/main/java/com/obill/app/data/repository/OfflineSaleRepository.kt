package com.obill.app.data.repository

import com.obill.app.data.local.DeviceCacheStore
import com.obill.app.data.local.OfflineSaleOutboxStore
import com.obill.app.data.local.PaketPriceCacheStore
import com.obill.app.data.offline.OfflineSaleRecord
import com.obill.app.data.offline.OfflineSaleSyncStatus
import com.obill.app.data.paket.PaketPriceResolver
import com.obill.app.data.remote.SellerApi
import com.obill.app.data.remote.SubmitSaleRequest

data class OfflineSyncResult(
    val attempted: Int,
    val synced: Int,
    val failed: Int,
)

/**
 * Menyimpan transaksi offline dan mengirimkannya ke server saat API tersedia.
 */
class OfflineSaleRepository(
    private val api: SellerApi,
    private val outbox: OfflineSaleOutboxStore,
    private val paketPriceCache: PaketPriceCacheStore,
    private val deviceCache: DeviceCacheStore,
) {

    suspend fun enqueueLocalSale(
        profileName: String,
        noWa: String,
        kodeVoucher: String,
        sellingPrice: String?,
        deviceLabel: String?,
        paketIdHint: Int? = null,
        deviceIdHint: String? = null,
    ): OfflineSaleRecord {
        val paketCache = paketPriceCache.load()
        val paketId = paketIdHint
            ?: PaketPriceResolver.resolvePaketId(paketCache, profileName)
        val deviceId = deviceIdHint
            ?: paketCache?.paket
                ?.firstOrNull { it.id == paketId?.toString() || it.namaBandwidth == profileName }
                ?.deviceId
            ?: deviceCache.preferredDeviceId()
        val record = OfflineSaleRecord(
            localId = OfflineSaleOutboxStore.newLocalId(),
            createdAtMillis = System.currentTimeMillis(),
            profileName = profileName,
            paketId = paketId,
            deviceId = deviceId,
            deviceLabel = deviceLabel,
            noWa = noWa,
            kodeVoucher = kodeVoucher,
            sellingPrice = sellingPrice,
            syncStatus = OfflineSaleSyncStatus.PENDING.name,
        )
        outbox.enqueue(record)
        return record
    }

    suspend fun allSales(): List<OfflineSaleRecord> = outbox.loadAll()

    suspend fun pendingCount(): Int = outbox.pendingForSync().size

    /**
     * Kirim semua transaksi pending/failed ke POST submit_sale.
     * Field opsional already_provisioned menandai user sudah dibuat di MikroTik lokal.
     */
    suspend fun syncPendingToServer(): OfflineSyncResult {
        val pending = outbox.pendingForSync()
        if (pending.isEmpty()) return OfflineSyncResult(0, 0, 0)

        val paketCache = paketPriceCache.load()
        var synced = 0
        var failed = 0

        for (sale in pending) {
            outbox.markSyncing(sale.localId)
            val paketId = sale.paketId
                ?: PaketPriceResolver.resolvePaketId(paketCache, sale.profileName)

            if (paketId == null) {
                outbox.markFailed(
                    sale.localId,
                    "paket_id tidak ditemukan untuk profil \"${sale.profileName}\". Sinkron paket saat online.",
                )
                failed++
                continue
            }

            val result = runCatching {
                api.submitSale(
                    SubmitSaleRequest(
                        paketId = paketId,
                        noWa = sale.noWa,
                        kodeVoucher = sale.kodeVoucher,
                        deviceId = sale.deviceId,
                        alreadyProvisioned = true,
                        offlineCreatedAt = sale.createdAtMillis,
                    ),
                ).also { res ->
                    if (!res.success) error(res.message ?: "Sync transaksi gagal")
                }
            }

            result.fold(
                onSuccess = { res ->
                    outbox.markSynced(sale.localId, res.saleId)
                    synced++
                },
                onFailure = { e ->
                    outbox.markFailed(
                        sale.localId,
                        e.message?.takeIf { it.isNotBlank() } ?: "Sync gagal",
                    )
                    failed++
                },
            )
        }

        return OfflineSyncResult(
            attempted = pending.size,
            synced = synced,
            failed = failed,
        )
    }
}
