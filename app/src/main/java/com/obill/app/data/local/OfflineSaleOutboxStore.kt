package com.obill.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.obill.app.data.offline.OfflineSaleRecord
import com.obill.app.data.offline.OfflineSaleSyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.offlineSaleDataStore by preferencesDataStore(name = "obill_offline_sales")

/**
 * Outbox transaksi yang dibuat saat API offline (MikroTik lokal).
 * Disinkronkan ke POST api/seller/submit_sale saat server kembali tersedia.
 */
class OfflineSaleOutboxStore(
    private val context: Context,
    private val json: Json,
) {
    private val recordsKey = stringPreferencesKey("offline_sales_json")

    suspend fun enqueue(record: OfflineSaleRecord) {
        val list = loadAll().toMutableList()
        list.add(0, record)
        saveAll(list)
    }

    suspend fun loadAll(): List<OfflineSaleRecord> {
        val raw = context.offlineSaleDataStore.data.first()[recordsKey] ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(OfflineSaleRecord.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun pendingForSync(): List<OfflineSaleRecord> =
        loadAll().filter { it.isAwaitingSync() }
            .sortedBy { it.createdAtMillis }

    suspend fun update(record: OfflineSaleRecord) {
        val list = loadAll().map { if (it.localId == record.localId) record else it }
        saveAll(list)
    }

    suspend fun markSyncing(localId: String) {
        updateStatus(localId, OfflineSaleSyncStatus.SYNCING, lastError = null)
    }

    suspend fun markSynced(localId: String, remoteSaleId: Int?) {
        val list = loadAll().map {
            if (it.localId != localId) it
            else it.copy(
                syncStatus = OfflineSaleSyncStatus.SYNCED.name,
                remoteSaleId = remoteSaleId,
                syncedAtMillis = System.currentTimeMillis(),
                lastError = null,
            )
        }
        saveAll(list)
    }

    suspend fun markFailed(localId: String, error: String) {
        updateStatus(localId, OfflineSaleSyncStatus.FAILED, lastError = error)
    }

    private suspend fun updateStatus(
        localId: String,
        status: OfflineSaleSyncStatus,
        lastError: String?,
    ) {
        val list = loadAll().map {
            if (it.localId != localId) it
            else it.copy(syncStatus = status.name, lastError = lastError)
        }
        saveAll(list)
    }

    private suspend fun saveAll(list: List<OfflineSaleRecord>) {
        val encoded = json.encodeToString(ListSerializer(OfflineSaleRecord.serializer()), list)
        context.offlineSaleDataStore.edit { it[recordsKey] = encoded }
    }

    companion object {
        fun newLocalId(): String = UUID.randomUUID().toString()
    }
}
