package com.obill.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.featureAccessDataStore by preferencesDataStore(name = "obill_feature_access")

/**
 * Cache akses fitur seller (whitelist admin).
 * Default false — menu PPOB disembunyikan sampai server bilang aktif.
 */
class FeatureAccessStore(private val context: Context) {

    private val ppobAccessKey = booleanPreferencesKey("ppob_access")

    val ppobAccess: Flow<Boolean> = context.featureAccessDataStore.data.map { prefs ->
        prefs[ppobAccessKey] ?: false
    }

    suspend fun ppobAccessOnce(): Boolean = ppobAccess.first()

    suspend fun setPpobAccess(enabled: Boolean) {
        context.featureAccessDataStore.edit { it[ppobAccessKey] = enabled }
    }

    suspend fun clear() {
        context.featureAccessDataStore.edit { it.remove(ppobAccessKey) }
    }
}
