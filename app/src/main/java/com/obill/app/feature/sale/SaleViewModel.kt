package com.obill.app.feature.sale

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obill.app.BuildConfig
import com.obill.app.data.mikrotik.HiddenHotspotProfiles
import com.obill.app.data.mikrotik.MikroTikHotspotClient
import com.obill.app.data.remote.PaketItemDto
import com.obill.app.data.repository.AuthRepository
import com.obill.app.data.repository.OfflineSaleRepository
import com.obill.app.data.repository.SellerRepository
import com.obill.app.data.sync.OfflineSaleSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class SaleUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val paket: List<PaketItemDto> = emptyList(),
    val canTransact: Boolean = true,
    val sellerDeviceId: String? = null,
    val sellerAllLocations: Boolean = false,
    /** True jika transaksi diproses ke MikroTik lokal (paket dari cache API). */
    val isLocalMikroTik: Boolean = false,
    /** True jika daftar/harga paket dari cache API offline. */
    val pricesFromLocalCache: Boolean = false,
    val localRouterLabel: String? = null,
    val submitLoading: Boolean = false,
    val submitError: String? = null,
    val submitSuccessMessage: String? = null,
    val saleId: Int? = null,
    val kodeVoucher: String? = null,
    /** Voucher bonus B1G1 dari server; kosong jika bukan B1G1. */
    val voucherGratis: String? = null,
    val transactionDeviceId: String? = null,
    val receiptPreview: String? = null,
    /** Ringkasan hasil submit_sale dari server (tidak dihitung di client). */
    val resultHargaNormal: Double? = null,
    val resultHargaBayar: Double? = null,
    val resultDiskon: Double? = null,
    val resultDiskonAktif: Boolean? = null,
    val resultDiskonMetode: String? = null,
    val resultDiskonProgram: String? = null,
    val resultB1g1: Boolean? = null,
)

class SaleViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository,
    private val mikroTikClient: MikroTikHotspotClient,
    private val offlineSaleRepository: OfflineSaleRepository,
    private val appContext: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(SaleUiState())
    val state: StateFlow<SaleUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    isLocalMikroTik = false,
                    pricesFromLocalCache = false,
                )
            }

            val preferLocal = authRepository.isOfflineSession()
            if (preferLocal) {
                loadOfflineSaleFromCachedApiPaket(
                    fallbackError = "Tidak dapat terhubung ke MikroTik ${BuildConfig.MIKROTIK_HOST}:${BuildConfig.MIKROTIK_PORT}. " +
                        "Pastikan perangkat dalam jaringan yang sama dan API RouterOS aktif.",
                )
                return@launch
            }

            val p = sellerRepository.paket(allowCacheFallback = false)
            if (p.isSuccess) {
                applyPaketData(p.getOrThrow(), isLocalMikroTik = false, pricesFromLocalCache = false)
                return@launch
            }

            // API gagal → jual lokal: paket dari cache API, proses ke MikroTik.
            if (mikroTikClient.canConnect()) {
                loadOfflineSaleFromCachedApiPaket(
                    fallbackError = p.exceptionOrNull()?.message ?: "Gagal memuat data transaksi",
                )
            } else {
                _state.update {
                    it.copy(
                        loading = false,
                        error = p.exceptionOrNull()?.message
                            ?: "API tidak tersedia dan MikroTik lokal tidak terjangkau.",
                    )
                }
            }
        }
    }

    private fun applyPaketData(
        data: com.obill.app.data.remote.PaketData,
        isLocalMikroTik: Boolean,
        pricesFromLocalCache: Boolean,
        localRouterLabel: String? = null,
    ) {
        if (!data.canTransact) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "Hubungi admin, lokasi seller belum diset.",
                    canTransact = false,
                    paket = emptyList(),
                    sellerDeviceId = data.sellerDeviceId,
                    sellerAllLocations = data.sellerAllLocations,
                    isLocalMikroTik = isLocalMikroTik,
                    pricesFromLocalCache = pricesFromLocalCache,
                    localRouterLabel = localRouterLabel,
                )
            }
            return
        }

        val paket = data.paket
            .filterNot { item -> HiddenHotspotProfiles.isHidden(item.namaBandwidth) }
            .filter { it.id.isNotBlank() || !it.namaBandwidth.isNullOrBlank() }

        val error = when {
            paket.isEmpty() -> "Belum ada profil paket tersinkron untuk lokasi Anda."
            else -> null
        }

        _state.update {
            it.copy(
                loading = false,
                error = error,
                canTransact = true,
                paket = paket,
                sellerDeviceId = data.sellerDeviceId,
                sellerAllLocations = data.sellerAllLocations,
                isLocalMikroTik = isLocalMikroTik,
                pricesFromLocalCache = pricesFromLocalCache,
                localRouterLabel = localRouterLabel,
            )
        }
    }

    /**
     * Mode offline: jenis paket selalu dari cache GET api/seller/paket
     * (tersimpan saat API pernah online). MikroTik hanya untuk provisioning.
     */
    private suspend fun loadOfflineSaleFromCachedApiPaket(fallbackError: String) {
        if (!mikroTikClient.canConnect()) {
            _state.update {
                it.copy(
                    loading = false,
                    error = fallbackError,
                )
            }
            return
        }

        val cached = sellerRepository.cachedPaket()
        if (cached == null) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "Belum ada daftar paket tersimpan. " +
                        "Login/online sekali agar jenis paket dari API tersimpan, lalu coba lagi saat offline.",
                )
            }
            return
        }

        val identity = mikroTikClient.routerIdentity()
        val label = identity?.takeIf { it.isNotBlank() } ?: "MikroTik ${BuildConfig.MIKROTIK_HOST}"
        applyPaketData(
            data = cached,
            isLocalMikroTik = true,
            pricesFromLocalCache = true,
            localRouterLabel = label,
        )
    }

    fun submit(
        paketId: String,
        noWa: String,
    ) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    submitLoading = true,
                    submitError = null,
                    submitSuccessMessage = null,
                    saleId = null,
                    kodeVoucher = null,
                    voucherGratis = null,
                    transactionDeviceId = null,
                    receiptPreview = null,
                    resultHargaNormal = null,
                    resultHargaBayar = null,
                    resultDiskon = null,
                    resultDiskonAktif = null,
                    resultDiskonMetode = null,
                    resultDiskonProgram = null,
                    resultB1g1 = null,
                )
            }

            if (_state.value.isLocalMikroTik) {
                val paketItem = _state.value.paket.firstOrNull { it.id == paketId }
                val profileName = paketItem?.namaBandwidth?.trim()?.takeIf { it.isNotEmpty() }
                    ?: paketId
                // Tampilkan harga bayar hasil perhitungan server (cache); server tetap
                // menghitung ulang diskon saat transaksi disinkronkan.
                val priceLabel = paketItem?.hargaBayarString
                val paketIdInt = paketItem?.id?.toIntOrNull()
                val lokasi = paketItem?.deviceId?.takeIf { it.isNotBlank() }
                    ?: _state.value.sellerDeviceId?.takeIf { it.isNotBlank() && it != "Semua lokasi" }
                    ?: _state.value.localRouterLabel
                    ?: BuildConfig.MIKROTIK_HOST
                val kodeVoucher = generateKodeVoucher4()
                submitLocalMikroTik(
                    profileName = profileName,
                    lokasi = lokasi,
                    noWa = noWa,
                    kodeVoucher = kodeVoucher,
                    sellingPrice = priceLabel,
                    paketIdHint = paketIdInt,
                    deviceIdHint = paketItem?.deviceId,
                )
            } else {
                val idInt = paketId.toIntOrNull()
                if (idInt == null) {
                    _state.update {
                        it.copy(submitLoading = false, submitError = "ID paket tidak valid.")
                    }
                    return@launch
                }
                sellerRepository.submitSale(idInt, noWa, deviceId = _state.value.paket
                    .firstOrNull { it.id == paketId }?.deviceId).fold(
                    onSuccess = { res ->
                        _state.update {
                            it.copy(
                                submitLoading = false,
                                submitSuccessMessage = res.message ?: "Berhasil",
                                saleId = res.saleId,
                                kodeVoucher = res.kodeVoucher,
                                voucherGratis = res.voucherGratisOrEmpty,
                                transactionDeviceId = res.deviceId,
                                receiptPreview = res.receiptPreview,
                                resultHargaNormal = res.hargaNormal,
                                resultHargaBayar = res.hargaBayar,
                                resultDiskon = res.diskon,
                                resultDiskonAktif = res.diskonAktif,
                                resultDiskonMetode = res.diskonMetode,
                                resultDiskonProgram = res.diskonProgram,
                                resultB1g1 = res.b1g1,
                            )
                        }
                    },
                    onFailure = { e ->
                        _state.update {
                            it.copy(
                                submitLoading = false,
                                submitError = e.message ?: "Gagal",
                                saleId = null,
                                kodeVoucher = null,
                                voucherGratis = null,
                                transactionDeviceId = null,
                                receiptPreview = null,
                                resultHargaNormal = null,
                                resultHargaBayar = null,
                                resultDiskon = null,
                                resultDiskonAktif = null,
                                resultDiskonMetode = null,
                                resultDiskonProgram = null,
                                resultB1g1 = null,
                            )
                        }
                    },
                )
            }
        }
    }

    private suspend fun submitLocalMikroTik(
        profileName: String,
        lokasi: String,
        noWa: String,
        kodeVoucher: String,
        sellingPrice: String?,
        paketIdHint: Int?,
        deviceIdHint: String?,
    ) {
        mikroTikClient.createHotspotUser(
            username = kodeVoucher,
            password = noWa,
            profileName = profileName,
        ).fold(
            onSuccess = {
                runCatching {
                    offlineSaleRepository.enqueueLocalSale(
                        profileName = profileName,
                        noWa = noWa,
                        kodeVoucher = kodeVoucher,
                        sellingPrice = sellingPrice,
                        deviceLabel = lokasi,
                        paketIdHint = paketIdHint,
                        deviceIdHint = deviceIdHint,
                    )
                }
                OfflineSaleSyncWorker.enqueueNow(appContext)
                val preview = buildLocalReceipt(
                    profileName = profileName,
                    lokasi = lokasi,
                    noWa = noWa,
                    voucher = kodeVoucher,
                    sellingPrice = sellingPrice,
                )
                _state.update {
                    it.copy(
                        submitLoading = false,
                        submitSuccessMessage = "User hotspot berhasil dibuat. Transaksi disimpan lokal & akan disinkron ke server saat online.",
                        saleId = null,
                        kodeVoucher = kodeVoucher,
                        transactionDeviceId = lokasi,
                        receiptPreview = preview,
                    )
                }
            },
            onFailure = { e ->
                _state.update {
                    it.copy(
                        submitLoading = false,
                        submitError = e.message ?: "Gagal membuat user di MikroTik.",
                        saleId = null,
                        kodeVoucher = null,
                        transactionDeviceId = null,
                        receiptPreview = null,
                    )
                }
            },
        )
    }

    private fun buildLocalReceipt(
        profileName: String,
        lokasi: String,
        noWa: String,
        voucher: String,
        sellingPrice: String?,
    ): String {
        val stamp = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("id", "ID")).format(Date())
        val harga = formatHargaReceipt(sellingPrice)
        return buildString {
            appendLine("=== OBill — Transaksi Lokal ===")
            appendLine("Tanggal : $stamp")
            appendLine("Mode    : MikroTik langsung")
            appendLine("Router  : ${BuildConfig.MIKROTIK_HOST}:${BuildConfig.MIKROTIK_PORT}")
            appendLine("Lokasi  : $lokasi")
            appendLine("Profil  : $profileName")
            appendLine("Harga   : $harga")
            appendLine("User    : $voucher")
            appendLine("Pass    : $noWa")
            appendLine("No. WA  : $noWa")
            appendLine("==============================")
            appendLine("User hotspot telah ditambahkan ke router.")
        }
    }

    private fun formatHargaReceipt(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return "—"
        val digits = s.filter { it.isDigit() }
        if (digits.isEmpty()) return "Rp $s"
        val n = digits.toLongOrNull() ?: return "Rp $s"
        val formatted = String.format(Locale.US, "%,d", n).replace(',', '.')
        return "Rp $formatted"
    }

    fun clearSubmitMessage() {
        _state.update {
            it.copy(
                submitError = null,
                submitSuccessMessage = null,
                saleId = null,
                kodeVoucher = null,
                voucherGratis = null,
                transactionDeviceId = null,
                receiptPreview = null,
                resultHargaNormal = null,
                resultHargaBayar = null,
                resultDiskon = null,
                resultDiskonAktif = null,
                resultDiskonMetode = null,
                resultDiskonProgram = null,
                resultB1g1 = null,
            )
        }
    }

    companion object {
        fun factory(
            sellerRepository: SellerRepository,
            authRepository: AuthRepository,
            mikroTikClient: MikroTikHotspotClient,
            offlineSaleRepository: OfflineSaleRepository,
            context: Context,
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SaleViewModel(
                    sellerRepository,
                    authRepository,
                    mikroTikClient,
                    offlineSaleRepository,
                    context.applicationContext,
                ) as T
        }
    }
}

private fun generateKodeVoucher4(): String {
    val letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    val digits = "0123456789"
    val all = letters + digits
    while (true) {
        val s = buildString {
            repeat(4) { append(all[Random.nextInt(all.length)]) }
        }
        val hasLetter = s.any { it in letters }
        val hasDigit = s.any { it in digits }
        if (hasLetter && hasDigit) return s
    }
}
