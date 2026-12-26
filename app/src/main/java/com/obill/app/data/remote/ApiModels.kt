package com.obill.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class LoginResponse(
    val success: Boolean,
    val token: String? = null,
    val user: LoginUserDto? = null,
    val message: String? = null,
    val features: SellerFeaturesDto? = null,
    @SerialName("ppob_access") val ppobAccess: Boolean? = null,
) {
    /** true jika admin mengizinkan menu PPOB. */
    fun resolvePpobAccess(): Boolean =
        features?.isPpobEnabled() == true ||
            ppobAccess == true ||
            user?.ppobAccess == true
}

@Serializable
data class LoginUserDto(
    val id: Int? = null,
    val name: String? = null,
    val email: String? = null,
    @SerialName("deviceId") val deviceId: String? = null,
    val saldo: Double? = null,
    @SerialName("ppob_access") val ppobAccess: Boolean? = null,
)

@Serializable
data class SellerFeaturesDto(
    val ppob: Boolean? = null,
    @SerialName("ppob_access") val ppobAccess: Boolean? = null,
) {
    fun isPpobEnabled(): Boolean = ppob == true || ppobAccess == true
}

@Serializable
data class SellerFeaturesResponse(
    val success: Boolean = false,
    val message: String? = null,
    val features: SellerFeaturesDto? = null,
    @SerialName("ppob_access") val ppobAccess: Boolean? = null,
) {
    fun resolvePpobAccess(): Boolean =
        features?.isPpobEnabled() == true || ppobAccess == true
}

@Serializable
data class ApiMessageResponse(
    val success: Boolean? = null,
    val message: String? = null,
)

@Serializable
data class DashboardEnvelope(
    val success: Boolean,
    val data: DashboardData? = null,
    val message: String? = null,
)

@Serializable
data class DashboardData(
    val tagihan: Double = 0.0,
    @SerialName("tagihan_bulan") val tagihanBulan: Double = 0.0,
    @SerialName("penjualan_bulan") val penjualanBulan: Double = 0.0,
    val komisi: Double = 0.0,
    @SerialName("komisi_bulan") val komisiBulan: Double = 0.0,
    @SerialName("count_transaksi") val countTransaksi: Int = 0,
    @SerialName("count_transaksi_bulan") val countTransaksiBulan: Int = 0,
    @SerialName("jml_penjualan_hari_ini") val jmlPenjualanHariIni: Int = 0,
    @SerialName("hpp_hari_ini") val hppHariIni: Double = 0.0,
    @SerialName("komisi_hari_ini") val komisiHariIni: Double = 0.0,
    val penjualan: List<PenjualanItemDto> = emptyList(),
)

@Serializable
data class PenjualanItemDto(
    val id: String,
    val buyer: String? = null,
    @SerialName("kode_voucher") val kodeVoucher: String? = null,
    val reporter: String? = null,
    val profil: String? = null,
    val tanggal: String? = null,
    @SerialName("selling_price") val sellingPrice: String? = null,
    val komisi: String? = null,
    val hpp: String? = null,
    /** Field opsional bila server mencampur PPOB ke daftar penjualan. */
    val jenis: String? = null,
    val type: String? = null,
    val source: String? = null,
    @SerialName("trx_type") val trxType: String? = null,
    @SerialName("product_kind") val productKind: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("ref_id") val refId: String? = null,
    @SerialName("customer_no") val customerNo: String? = null,
    val status: String? = null,
    val token: String? = null,
    val sn: String? = null,
) {
    fun resolvedRefId(): String? =
        refId?.takeIf { it.isNotBlank() }
            ?: kodeVoucher?.takeIf { it.startsWith("PPOB", ignoreCase = true) }
            ?: id.takeIf { it.startsWith("PPOB", ignoreCase = true) }

    fun isPpobTransaction(): Boolean {
        val markers = listOfNotNull(jenis, type, source, trxType, productKind)
            .joinToString(" ")
            .lowercase()
        if (
            markers.contains("ppob") ||
            markers.contains("pln") ||
            markers.contains("prepaid") ||
            markers.contains("pasca") ||
            markers.contains("digiflazz") ||
            markers.contains("seller_app")
        ) {
            return true
        }
        if (!productKind.isNullOrBlank()) return true
        if (resolvedRefId() != null) return true
        val name = (productName ?: profil).orEmpty().lowercase()
        return name.contains("pln") || name.contains("ppob") || name.contains("token listrik")
    }
}

@Serializable
data class PaketEnvelope(
    val success: Boolean,
    val data: PaketData? = null,
    val message: String? = null,
)

@Serializable
data class PaketData(
    @SerialName("seller_device_id") val sellerDeviceId: String? = null,
    @SerialName("seller_all_locations") val sellerAllLocations: Boolean = false,
    @SerialName("can_transact") val canTransact: Boolean = true,
    val paket: List<PaketItemDto> = emptyList(),
    val harga: List<HargaItemDto> = emptyList(),
)

@Serializable
data class PaketItemDto(
    val id: String,
    @SerialName("nama_bandwidth") val namaBandwidth: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("time_limit") val timeLimit: String? = null,
    @SerialName("data_limit") val dataLimit: String? = null,
    @SerialName("selling_price") val sellingPrice: String? = null,
    val hpp: String? = null,
    @SerialName("is_sync") val isSync: String? = null,
    @SerialName("is_public") val isPublic: String? = null,
    /** Program diskon dihitung server (WIB). Field lama tetap dipertahankan. */
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("harga_normal") val hargaNormal: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("harga_bayar") val hargaBayar: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val diskon: Double? = null,
    /** `1` jika paket + lokasi masuk program diskon aktif. */
    @Serializable(with = FlexibleIntSerializer::class)
    @SerialName("diskon_aktif") val diskonAktif: Int? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    @SerialName("diskon_id") val diskonId: Int? = null,
    /** `"potongan"`, `"b1g1"`, atau null. */
    @SerialName("diskon_metode") val diskonMetode: String? = null,
    @SerialName("diskon_program") val diskonProgram: String? = null,
    /** `1` jika program Beli 1 Gratis 1 aktif untuk paket ini. */
    @Serializable(with = FlexibleIntSerializer::class)
    val b1g1: Int? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("hpp_charge") val hppCharge: Double? = null,
) {
    val isDiskonAktif: Boolean get() = diskonAktif == 1
    val isB1g1: Boolean get() = b1g1 == 1
    val diskonNominal: Double get() = diskon ?: 0.0

    /** Program potongan harga aktif dengan nominal > 0. */
    val hasPotongan: Boolean get() = isDiskonAktif && diskonNominal > 0.0

    /** Harga normal dari server; fallback ke `selling_price` untuk respons lama. */
    val hargaNormalEfektif: Double?
        get() = hargaNormal ?: sellingPrice?.trim()?.toDoubleOrNull()

    /** Harga yang ditampilkan & ditagihkan ke pembeli; fallback ke `selling_price`. */
    val hargaBayarEfektif: Double?
        get() = hargaBayar ?: hargaNormalEfektif

    /** Harga bayar sebagai string bulat (untuk struk lokal / cache offline). */
    val hargaBayarString: String?
        get() = hargaBayar?.let { kotlin.math.round(it).toLong().toString() }
            ?: hargaNormal?.let { kotlin.math.round(it).toLong().toString() }
            ?: sellingPrice
}

@Serializable
data class HargaItemDto(
    val id: String,
    @SerialName("kode_profil") val kodeProfil: String? = null,
    val harga: String? = null,
)

@Serializable
data class DevicesEnvelope(
    val success: Boolean = true,
    val data: DevicesData? = null,
    val message: String? = null,
)

@Serializable
data class DevicesData(
    @SerialName("seller_device_id") val sellerDeviceId: String? = null,
    @SerialName("seller_all_locations") val sellerAllLocations: Boolean = false,
    @SerialName("can_transact") val canTransact: Boolean = true,
    val device: DeviceDto? = null,
)

@Serializable
data class DeviceDto(
    val id: String,
    @SerialName("deviceId") val deviceId: String,
    val host: String? = null,
    val user: String? = null,
    val pass: String? = null,
    val port: String? = null,
    @SerialName("is_remove") val isRemove: String? = null,
)

@Serializable
data class SubmitSaleRequest(
    @SerialName("paket_id") val paketId: Int,
    @SerialName("no_wa") val noWa: String,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("kode_voucher") val kodeVoucher: String? = null,
    /** True jika user hotspot sudah dibuat di MikroTik lokal (sync offline). Server boleh mengabaikan field ini. */
    @SerialName("already_provisioned") val alreadyProvisioned: Boolean? = null,
    /** Epoch ms saat transaksi offline dibuat. Server boleh mengabaikan field ini. */
    @SerialName("offline_created_at") val offlineCreatedAt: Long? = null,
)

@Serializable
data class SubmitSaleResponse(
    val success: Boolean,
    val message: String? = null,
    @SerialName("sale_id") val saleId: Int? = null,
    @SerialName("kode_voucher") val kodeVoucher: String? = null,
    /** Username voucher bonus B1G1. Kosong `""` jika bukan B1G1. */
    @SerialName("voucher_gratis") val voucherGratis: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("harga_normal") val hargaNormal: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    @SerialName("harga_bayar") val hargaBayar: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val diskon: Double? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("diskon_aktif") val diskonAktif: Boolean? = null,
    @SerialName("diskon_metode") val diskonMetode: String? = null,
    @SerialName("diskon_program") val diskonProgram: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val b1g1: Boolean? = null,
    @SerialName("receipt_preview") val receiptPreview: String? = null,
) {
    val voucherGratisOrEmpty: String get() = voucherGratis?.trim().orEmpty()
}

@Serializable
data class HistoryEnvelope(
    val success: Boolean,
    val data: List<HistoryItemDto> = emptyList(),
    val pagination: HistoryPagination? = null,
    val message: String? = null,
)

@Serializable
data class HistoryPagination(
    val page: Int = 1,
    @SerialName("per_page") val perPage: Int = 50,
    val total: Int = 0,
    @SerialName("total_pages") val totalPages: Int = 1,
)

@Serializable
data class HistoryItemDto(
    val id: String,
    val buyer: String? = null,
    @SerialName("kode_voucher") val kodeVoucher: String? = null,
    val reporter: String? = null,
    val profil: String? = null,
    val tanggal: String? = null,
    @SerialName("selling_price") val sellingPrice: String? = null,
    val komisi: String? = null,
    @SerialName("seller_id") val sellerId: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
)

@Serializable
data class ReceiptEnvelope(
    val success: Boolean,
    val data: ReceiptData? = null,
    val message: String? = null,
)

@Serializable
data class ReceiptData(
    val sale: JsonObject? = null,
    @SerialName("receipt_preview") val receiptPreview: String? = null,
    @SerialName("receipt_url") val receiptUrl: String? = null,
) {
    private fun saleField(key: String): String? {
        val el = sale?.get(key) ?: return null
        if (el is kotlinx.serialization.json.JsonNull) return null
        val prim = el as? kotlinx.serialization.json.JsonPrimitive ?: return null
        return prim.content.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    /** Voucher bonus B1G1 dari `data.sale.voucher_gratis`; kosong jika tidak ada. */
    val voucherGratis: String get() = saleField("voucher_gratis").orEmpty()
    val saleHargaNormal: Double? get() = saleField("harga_normal")?.toDoubleOrNull()
    val saleDiskon: Double? get() = saleField("diskon")?.toDoubleOrNull()
    val saleDiskonId: String? get() = saleField("diskon_id")
    val saleDiskonMetode: String? get() = saleField("diskon_metode")
}

@Serializable
data class ResendReceiptRequest(
    val id: Int,
)

@Serializable
data class LaporanEnvelope(
    val success: Boolean,
    val data: LaporanData? = null,
    val message: String? = null,
)

@Serializable
data class LaporanData(
    @SerialName("date_dari") val dateDari: String? = null,
    @SerialName("date_sampai") val dateSampai: String? = null,
    @SerialName("jml_penjualan") val jmlPenjualan: Int = 0,
    @SerialName("total_tagihan") val totalTagihan: Double = 0.0,
    @SerialName("total_komisi") val totalKomisi: Double = 0.0,
)

@Serializable
data class ProfileEnvelope(
    val success: Boolean,
    val data: ProfileData? = null,
    val message: String? = null,
)

@Serializable
data class ProfileData(
    val id: Int? = null,
    val name: String? = null,
    val email: String? = null,
    @SerialName("deviceId") val deviceId: String? = null,
    val hp: String? = null,
    val image: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val saldo: Double? = null,
    @SerialName("date_created") val dateCreated: String? = null,
) {
    /** True jika seller sudah upload foto (bukan default.jpg/png). */
    val hasCustomPhoto: Boolean
        get() {
            val img = image?.trim()?.lowercase().orEmpty()
            if (img.isEmpty()) {
                val url = imageUrl.orEmpty()
                return url.isNotBlank() && !url.contains("default", ignoreCase = true)
            }
            return img != "default.jpg" && img != "default.png"
        }
}

/** Body POST `api/seller/update_profile` — kirim hanya field yang berubah (null dihilangkan). */
@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val hp: String? = null,
    val password: String? = null,
    @SerialName("current_password") val currentPassword: String? = null,
)

@Serializable
data class UpdateProfileEnvelope(
    val success: Boolean,
    val message: String? = null,
    @SerialName("updated_fields") val updatedFields: List<String> = emptyList(),
    val data: ProfileData? = null,
    val errors: List<String>? = null,
    val code: String? = null,
)

@Serializable
data class SaldoTopupHistoryEnvelope(
    val success: Boolean,
    val data: SaldoTopupHistoryData? = null,
    val message: String? = null,
)

@Serializable
data class SaldoTopupHistoryData(
    @SerialName("user_id") val userId: Int? = null,
    val month: Int? = null,
    val year: Int? = null,
    @SerialName("total_amount") val totalAmount: Long? = null,
    val items: List<SaldoTopupItemDto> = emptyList(),
)

@Serializable
data class SaldoTopupItemDto(
    val id: Int,
    @SerialName("user_id") val userId: Int? = null,
    val amount: Long? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("created_by") val createdBy: Int? = null,
    @SerialName("created_by_name") val createdByName: String? = null,
)

@Serializable
data class HistoryQuotaRequest(
    val ids: List<Int>,
)

@Serializable
data class RemoveExpiredRequest(
    @SerialName("sale_id") val saleId: Int,
)

@Serializable
data class QuotaInfoDto(
    val remaining: Long? = null,
    val limit: Long? = null,
    @SerialName("remaining_fmt") val remainingFmt: String? = null,
    @SerialName("limit_fmt") val limitFmt: String? = null,
    val valid: Boolean? = null,
)
