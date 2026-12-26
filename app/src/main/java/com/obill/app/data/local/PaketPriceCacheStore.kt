package com.obill.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.obill.app.data.remote.PaketData
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.paketPriceDataStore by preferencesDataStore(name = "obill_paket_price_cache")

/**
 * Penyimpanan lokal daftar paket + harga dari GET api/seller/paket.
 * Dipakai sebagai acuan jenis paket & harga saat API OBill tidak tersedia.
 */
class PaketPriceCacheStore(
    private val context: Context,
    private val json: Json,
) {
    private val paketJsonKey = stringPreferencesKey("paket_data_json")
    private val syncedAtKey = longPreferencesKey("paket_synced_at_ms")

    suspend fun save(data: PaketData) {
        val encoded = json.encodeToString(PaketData.serializer(), data)
        context.paketPriceDataStore.edit { prefs ->
            prefs[paketJsonKey] = encoded
            prefs[syncedAtKey] = System.currentTimeMillis()
        }
    }

    suspend fun load(): PaketData? {
        val prefs = context.paketPriceDataStore.data.first()
        val raw = prefs[paketJsonKey] ?: return null
        return runCatching {
            json.decodeFromString(PaketData.serializer(), raw)
        }.getOrNull()
    }

    suspend fun lastSyncedAtMillis(): Long? {
        val prefs = context.paketPriceDataStore.data.first()
        return prefs[syncedAtKey]
    }

    suspend fun clear() {
        context.paketPriceDataStore.edit { it.clear() }
    }
}
