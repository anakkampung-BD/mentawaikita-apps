package com.obill.app.data.offline

import kotlinx.serialization.Serializable

enum class OfflineSaleSyncStatus {
    PENDING,
    SYNCING,
    SYNCED,
    FAILED,
}

@Serializable
data class OfflineSaleRecord(
    val localId: String,
    val createdAtMillis: Long,
    val profileName: String,
    val paketId: Int? = null,
    val deviceId: String? = null,
    val deviceLabel: String? = null,
    val noWa: String,
    val kodeVoucher: String,
    val sellingPrice: String? = null,
    val syncStatus: String = OfflineSaleSyncStatus.PENDING.name,
    val lastError: String? = null,
    val remoteSaleId: Int? = null,
    val syncedAtMillis: Long? = null,
) {
    fun statusEnum(): OfflineSaleSyncStatus =
        runCatching { OfflineSaleSyncStatus.valueOf(syncStatus) }
            .getOrDefault(OfflineSaleSyncStatus.PENDING)

    fun isAwaitingSync(): Boolean =
        statusEnum() == OfflineSaleSyncStatus.PENDING ||
            statusEnum() == OfflineSaleSyncStatus.FAILED ||
            statusEnum() == OfflineSaleSyncStatus.SYNCING
}
