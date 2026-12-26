package com.obill.app.data.repository

import com.obill.app.data.local.DeviceCacheStore
import com.obill.app.data.local.PaketPriceCacheStore
import com.obill.app.data.remote.ApiMessageResponse
import com.obill.app.data.remote.DashboardData
import com.obill.app.data.remote.DevicesData
import com.obill.app.data.remote.HistoryEnvelope
import com.obill.app.data.remote.HistoryQuotaRequest
import com.obill.app.data.remote.LaporanData
import com.obill.app.data.remote.PaketData
import com.obill.app.data.remote.ProfileData
import com.obill.app.data.remote.QuotaInfoDto
import com.obill.app.data.remote.ReceiptData
import com.obill.app.data.remote.RemoveExpiredRequest
import com.obill.app.data.remote.ResendReceiptRequest
import com.obill.app.data.remote.SaldoTopupHistoryEnvelope
import com.obill.app.data.remote.SellerApi
import com.obill.app.data.remote.SubmitSaleRequest
import com.obill.app.data.remote.SubmitSaleResponse
import com.obill.app.data.remote.UpdateProfileEnvelope
import com.obill.app.data.remote.UpdateProfileRequest
import com.obill.app.data.remote.isPdfContent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream

data class UpdateProfileResult(
    val message: String,
    val updatedFields: List<String>,
    val data: ProfileData,
)
class SellerRepository(
    private val api: SellerApi,
    private val json: Json,
    private val paketPriceCache: PaketPriceCacheStore,
    private val deviceCache: DeviceCacheStore,
    /** Field `receipt_url` dari GET api/seller/receipt — sumber utama unduh PDF (API_SELLER.md). */
    private val downloadReceiptPdfFromReceiptUrl: suspend (String, File) -> Result<File>,
    /** Hanya dipakai jika unduh dari receipt_url tidak menghasilkan file PDF valid. */
    private val downloadReceiptPdfBySaleId: suspend (Int, File) -> Result<File>,
) {

    suspend fun dashboard(): Result<DashboardData> = runCatching {
        val res = api.dashboard()
        if (!res.success) error(res.message ?: "Gagal memuat dashboard")
        res.data ?: error("Data kosong")
    }

    /**
     * Ambil paket dari API dan simpan ke cache lokal.
     * Jika [allowCacheFallback] dan jaringan gagal, kembalikan cache.
     */
    suspend fun paket(allowCacheFallback: Boolean = true): Result<PaketData> {
        val remote = runCatching {
            val res = api.paket()
            if (!res.success) error(res.message ?: "Gagal memuat paket")
            res.data ?: error("Data kosong")
        }
        remote.getOrNull()?.let { data ->
            runCatching { paketPriceCache.save(data) }
            return Result.success(data)
        }
        if (!allowCacheFallback) {
            return Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Gagal memuat paket"))
        }
        val cached = paketPriceCache.load()
        return if (cached != null) {
            Result.success(cached)
        } else {
            Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Gagal memuat paket"))
        }
    }

    /** Snapshot cache harga/paket tanpa memanggil jaringan. */
    suspend fun cachedPaket(): PaketData? = paketPriceCache.load()

    /**
     * Paksa unduh ulang paket/harga dari API dan tulis cache.
     * Dipakai sinkronisasi berkala (WorkManager) dan splash.
     */
    suspend fun refreshPaketCache(): Result<PaketData> = runCatching {
        val res = api.paket()
        if (!res.success) error(res.message ?: "Gagal memuat paket")
        val data = res.data ?: error("Data kosong")
        paketPriceCache.save(data)
        data
    }

    suspend fun paketCacheLastSyncedAtMillis(): Long? = paketPriceCache.lastSyncedAtMillis()

    suspend fun devices(allowCacheFallback: Boolean = true): Result<DevicesData> {
        val remote = runCatching {
            val res = api.devices()
            if (!res.success) error(res.message ?: "Gagal memuat perangkat")
            res.data ?: error("Data kosong")
        }
        remote.getOrNull()?.let { data ->
            cacheDevicesData(data)
            return Result.success(data)
        }
        if (!allowCacheFallback) {
            return Result.failure(
                remote.exceptionOrNull() ?: IllegalStateException("Gagal memuat perangkat"),
            )
        }
        val cachedDevice = deviceCache.load().firstOrNull()
        val preferredId = deviceCache.preferredDeviceId()
        return if (cachedDevice != null || !preferredId.isNullOrBlank()) {
            Result.success(
                DevicesData(
                    sellerDeviceId = preferredId,
                    sellerAllLocations = preferredId == "Semua lokasi",
                    canTransact = !preferredId.isNullOrBlank(),
                    device = cachedDevice,
                ),
            )
        } else {
            Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Gagal memuat perangkat"))
        }
    }

    private suspend fun cacheDevicesData(data: DevicesData) {
        data.device?.let { device ->
            runCatching { deviceCache.save(listOf(device)) }
        }
        data.sellerDeviceId?.trim()?.takeIf { it.isNotEmpty() }?.let { id ->
            runCatching { deviceCache.savePreferredDeviceId(id) }
        }
    }

    suspend fun cachedPreferredDeviceId(): String? = deviceCache.preferredDeviceId()

    suspend fun rememberPreferredDeviceId(deviceId: String) {
        deviceCache.savePreferredDeviceId(deviceId)
    }

    suspend fun submitSale(
        paketId: Int,
        noWa: String,
        deviceId: String? = null,
    ): Result<SubmitSaleResponse> = runCatching {
        api.submitSale(
            SubmitSaleRequest(
                paketId = paketId,
                noWa = noWa,
                deviceId = deviceId?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ).also {
            if (!it.success) error(it.message ?: "Transaksi gagal")
        }
    }

    suspend fun history(page: Int, perPage: Int): Result<HistoryEnvelope> = runCatching {
        val res = api.history(page = page, perPage = perPage)
        if (!res.success) error(res.message ?: "Gagal memuat riwayat")
        res
    }

    suspend fun receipt(id: Int): Result<ReceiptData> = runCatching {
        val res = api.receipt(id)
        if (!res.success) error(res.message ?: "Struk tidak ditemukan")
        res.data ?: error("Data kosong")
    }

    suspend fun receiptPdfToFile(id: Int, outputFile: File): Result<File> = runCatching {
        val res = api.receipt(id)
        if (!res.success) error(res.message ?: "Struk tidak ditemukan")
        val data = res.data ?: error("Data kosong")
        val url = data.receiptUrl?.trim().orEmpty()
        if (url.isEmpty()) {
            error("receipt_url tidak tersedia dari API. Pastikan GET api/seller/receipt mengembalikan receipt_url.")
        }

        // Dokumentasi: PDF diunduh dari URL pada field receipt_url (bukan endpoint lain).
        val fromReceiptUrl = downloadReceiptPdfFromReceiptUrl(url, outputFile)
        if (fromReceiptUrl.isSuccess && outputFile.isPdfContent()) {
            return@runCatching fromReceiptUrl.getOrThrow()
        }
        outputFile.delete()

        // Cadangan jika respons bukan PDF (mis. HTML) — tetap coba endpoint API dengan Bearer.
        downloadReceiptPdfBySaleId(id, outputFile).getOrThrow()
    }

    suspend fun resendReceipt(id: Int): Result<ApiMessageResponse> = runCatching {
        val r = api.resendReceipt(ResendReceiptRequest(id))
        if (r.success != true) error(r.message ?: "Gagal kirim ulang")
        r
    }

    suspend fun laporan(dateDari: String, dateSampai: String): Result<LaporanData> = runCatching {
        val res = api.laporan(dateDari, dateSampai)
        if (!res.success) error(res.message ?: "Gagal memuat laporan")
        res.data ?: error("Data kosong")
    }

    suspend fun laporanPdfToFile(
        dateDari: String,
        dateSampai: String,
        outputFile: File,
    ): Result<File> = runCatching {
        val body: ResponseBody = api.laporanPdf(dateDari, dateSampai)
        saveResponseBodyToFile(body, outputFile)
        outputFile
    }

    suspend fun historyQuota(ids: List<Int>): Result<Map<String, QuotaInfoDto>> = runCatching {
        if (ids.isEmpty()) return@runCatching emptyMap()
        val raw = api.historyQuota(HistoryQuotaRequest(ids = ids)).string()
        json.decodeFromString<Map<String, QuotaInfoDto>>(raw)
    }

    suspend fun removeExpired(saleId: Int): Result<ApiMessageResponse> = runCatching {
        api.removeExpired(RemoveExpiredRequest(saleId)).also {
            if (it.success != true) error(it.message ?: "Gagal menghapus user")
        }
    }

    suspend fun profile(): Result<ProfileData> = runCatching {
        val res = api.profile()
        if (!res.success) error(res.message ?: "Gagal memuat profil")
        val data = res.data ?: error("Data kosong")
        data.deviceId?.takeIf { it.isNotBlank() }?.let { deviceCache.savePreferredDeviceId(it) }
        data
    }

    /**
     * Update profil seller (nama, HP, dan/atau password).
     * Kirim hanya field yang berubah; jangan sertakan email.
     */
    suspend fun updateProfile(
        name: String? = null,
        hp: String? = null,
        password: String? = null,
        currentPassword: String? = null,
    ): Result<UpdateProfileResult> = runCatching {
        if (name == null && hp == null && password == null) {
            error("Tidak ada data yang diubah. Kirim minimal salah satu: name, hp, password.")
        }
        val response = api.updateProfile(
            UpdateProfileRequest(
                name = name,
                hp = hp,
                password = password,
                currentPassword = currentPassword,
            ),
        )
        val envelope = parseUpdateProfileEnvelope(response)
        if (!envelope.success) {
            error(envelope.message ?: "Gagal memperbarui profil")
        }
        val data = envelope.data ?: error("Data profil kosong")
        data.deviceId?.takeIf { it.isNotBlank() }?.let { deviceCache.savePreferredDeviceId(it) }
        UpdateProfileResult(
            message = envelope.message ?: "Profil berhasil diperbarui.",
            updatedFields = envelope.updatedFields,
            data = data,
        )
    }

    /**
     * Upload foto profil (multipart field `photo`). File JPEG/PNG/WEBP, maks 5 MB.
     */
    suspend fun updateProfilePhoto(
        imageBytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Result<UpdateProfileResult> = runCatching {
        if (imageBytes.isEmpty()) error("File foto kosong.")
        if (imageBytes.size > 5 * 1024 * 1024) {
            error("Ukuran foto melebihi 5 MB.")
        }
        val fileBody = imageBytes.toRequestBody(mimeType.toMediaTypeOrNull() ?: "image/jpeg".toMediaType())
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("photo", fileName, fileBody)
            .build()
        val response = api.updateProfilePhoto(multipart)
        parseProfileMutationResponse(response, fallbackMessage = "Foto profil berhasil diunggah.")
    }

    /** Reset foto profil ke default (`remove_photo=1`). */
    suspend fun removeProfilePhoto(): Result<UpdateProfileResult> = runCatching {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("remove_photo", "1")
            .build()
        val response = api.updateProfilePhoto(multipart)
        parseProfileMutationResponse(response, fallbackMessage = "Foto profil berhasil dihapus.")
    }

    private suspend fun parseProfileMutationResponse(
        response: Response<UpdateProfileEnvelope>,
        fallbackMessage: String,
    ): UpdateProfileResult {
        val envelope = parseUpdateProfileEnvelope(response)
        if (!envelope.success) {
            error(envelope.message ?: "Gagal memperbarui foto profil")
        }
        val data = envelope.data ?: error("Data profil kosong")
        data.deviceId?.takeIf { it.isNotBlank() }?.let { deviceCache.savePreferredDeviceId(it) }
        return UpdateProfileResult(
            message = envelope.message ?: fallbackMessage,
            updatedFields = envelope.updatedFields,
            data = data,
        )
    }

    private fun parseUpdateProfileEnvelope(response: Response<UpdateProfileEnvelope>): UpdateProfileEnvelope {
        response.body()?.let { return it }
        val raw = response.errorBody()?.string().orEmpty()
        if (raw.isNotBlank()) {
            return try {
                json.decodeFromString(UpdateProfileEnvelope.serializer(), raw)
            } catch (_: Exception) {
                UpdateProfileEnvelope(
                    success = false,
                    message = raw.takeIf { it.isNotBlank() } ?: "HTTP ${response.code()}",
                )
            }
        }
        return UpdateProfileEnvelope(
            success = false,
            message = "HTTP ${response.code()}",
        )
    }

    /**
     * Riwayat top-up saldo (default bulan & tahun berjalan). [userId] opsional; jika null, server pakai id dari token.
     */
    suspend fun saldoTopupHistory(
        userId: Int? = null,
        month: Int? = null,
        year: Int? = null,
    ): Result<SaldoTopupHistoryEnvelope> = runCatching {
        val res = api.saldoTopupHistory(userId = userId, month = month, year = year)
        if (!res.success) error(res.message ?: "Gagal memuat riwayat top-up saldo")
        res
    }

    private fun saveResponseBodyToFile(body: ResponseBody, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            body.byteStream().use { input -> input.copyTo(out) }
        }
    }
}
