package com.obill.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.obill.app.data.remote.DeviceDto
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.deviceCacheDataStore by preferencesDataStore(name = "obill_device_cache")

/** Cache daftar router dari GET api/seller/devices untuk resolusi sync offline. */
class DeviceCacheStore(
    private val context: Context,
    private val json: Json,
) {
    private val devicesKey = stringPreferencesKey("devices_json")
    private val preferredDeviceIdKey = stringPreferencesKey("preferred_device_id")

    suspend fun save(devices: List<DeviceDto>) {
        val encoded = json.encodeToString(ListSerializer(DeviceDto.serializer()), devices)
        context.deviceCacheDataStore.edit { prefs ->
            prefs[devicesKey] = encoded
            if (devices.isNotEmpty() && prefs[preferredDeviceIdKey].isNullOrBlank()) {
                prefs[preferredDeviceIdKey] = devices.first().deviceId
            }
        }
    }

    suspend fun load(): List<DeviceDto> {
        val raw = context.deviceCacheDataStore.data.first()[devicesKey] ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(DeviceDto.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun savePreferredDeviceId(deviceId: String) {
        val id = deviceId.trim()
        if (id.isEmpty()) return
        context.deviceCacheDataStore.edit { it[preferredDeviceIdKey] = id }
    }

    suspend fun preferredDeviceId(): String? =
        context.deviceCacheDataStore.data.first()[preferredDeviceIdKey]
            ?.takeIf { it.isNotBlank() }
            ?: load().firstOrNull()?.deviceId
}
