package com.obill.app.data.paket

import com.obill.app.data.remote.PaketData

/**
 * Mencocokkan nama profil hotspot MikroTik dengan harga / id paket dari cache API seller.
 */
object PaketPriceResolver {

    fun resolveSellingPrice(cache: PaketData?, profileName: String): String? {
        val key = profileName.trim()
        if (key.isEmpty() || cache == null) return null

        cache.paket.firstOrNull { paketMatches(it.namaBandwidth, it.id, key) }
            ?.sellingPrice
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("Lokal", ignoreCase = true) }
            ?.let { return it }

        cache.harga.firstOrNull { hargaMatches(it.kodeProfil, key) }
            ?.harga
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }

        return null
    }

    /** ID paket integer untuk submit_sale / sync offline. */
    fun resolvePaketId(cache: PaketData?, profileName: String): Int? {
        val key = profileName.trim()
        if (key.isEmpty() || cache == null) return null
        val idStr = cache.paket.firstOrNull { paketMatches(it.namaBandwidth, it.id, key) }?.id
            ?: return null
        return idStr.trim().toIntOrNull()
    }

    private fun paketMatches(namaBandwidth: String?, id: String, key: String): Boolean {
        if (namaBandwidth?.trim()?.equals(key, ignoreCase = true) == true) return true
        if (id.trim().equals(key, ignoreCase = true)) return true
        return false
    }

    private fun hargaMatches(kodeProfil: String?, key: String): Boolean =
        kodeProfil?.trim()?.equals(key, ignoreCase = true) == true
}
