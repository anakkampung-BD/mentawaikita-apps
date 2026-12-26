package com.obill.app.feature.dashboard

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obill.app.BuildConfig
import com.obill.app.data.mikrotik.MikroTikHotspotClient
import com.obill.app.data.mikrotik.MikroTikHotspotInsight
import com.obill.app.data.offline.OfflineSaleRecord
import com.obill.app.data.offline.OfflineSaleSyncStatus
import com.obill.app.data.remote.DashboardData
import com.obill.app.data.remote.PenjualanItemDto
import com.obill.app.data.remote.ProfileData
import com.obill.app.data.remote.isPdfContent
import com.obill.app.data.repository.AppUpdateRepository
import com.obill.app.data.repository.AuthRepository
import com.obill.app.data.repository.OfflineSaleRepository
import com.obill.app.data.repository.OfflineSyncResult
import com.obill.app.data.repository.PpobRepository
import com.obill.app.data.repository.SellerRepository
import com.obill.app.data.sync.OfflineSaleSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OfflineDashboardStats(
    val pendingCount: Int = 0,
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val totalOfflineCount: Int = 0,
    val revenuePending: Double = 0.0,
    val revenueToday: Double = 0.0,
    val trxToday: Int = 0,
    val recent: List<OfflineSaleRecord> = emptyList(),
)

data class DashboardUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: DashboardData? = null,
    val lastSyncAtMillis: Long? = null,
    val sellerProfile: ProfileData? = null,
    val isUpToDate: Boolean = false,
    val receiptLoading: Boolean = false,
    val receiptError: String? = null,
    val receiptUri: Uri? = null,
    /** Mode lokal: API dashboard gagal / sesi offline. */
    val isOfflineMode: Boolean = false,
    val hotspotInsight: MikroTikHotspotInsight? = null,
    val hotspotError: String? = null,
    val offlineStats: OfflineDashboardStats? = null,
    val syncMessage: String? = null,
    val syncingOfflineSales: Boolean = false,
    /** Whitelist admin — tampilkan tombol PPOB hanya jika true. */
    val ppobAccessEnabled: Boolean = false,
    /** Saldo deposit Digiflazz (PPOB), bukan saldo hotspot. */
    val ppobBalance: Double? = null,
    /** Daftar gabungan Hotspot + PPOB untuk baris Transaksi terbaru. */
    val recentTransactions: List<DashboardRecentTx> = emptyList(),
)

class DashboardViewModel(
    private val sellerRepository: SellerRepository,
    private val appUpdateRepository: AppUpdateRepository,
    private val authRepository: AuthRepository,
    private val offlineSaleRepository: OfflineSaleRepository,
    private val mikroTikClient: MikroTikHotspotClient,
    private val ppobRepository: PpobRepository,
    private val appContext: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.ppobAccess.collect { enabled ->
                _state.update { it.copy(ppobAccessEnabled = enabled) }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    isUpToDate = false,
                    syncMessage = null,
                )
            }

            if (authRepository.isOfflineSession()) {
                loadOfflineDashboard(apiError = null)
                return@launch
            }

            // Refresh whitelist PPOB tanpa perlu login ulang.
            refreshPpobAccessInternal()

            sellerRepository.dashboard().fold(
                onSuccess = { d ->
                    _state.update {
                        it.copy(
                            loading = false,
                            data = d,
                            error = null,
                            isOfflineMode = false,
                            hotspotInsight = null,
                            hotspotError = null,
                            lastSyncAtMillis = System.currentTimeMillis(),
                            recentTransactions = d.penjualan.map { it.toDashboardRecentTx() },
                        )
                    }

                    sellerRepository.profile().fold(
                        onSuccess = { profile ->
                            _state.update { it.copy(sellerProfile = profile) }
                        },
                        onFailure = {
                            _state.update { it.copy(sellerProfile = null) }
                        },
                    )

                    mergePpobIntoRecent(d.penjualan)
                    refreshPpobBalanceInternal()

                    // Sync transaksi offline → server, lalu refresh dashboard jika ada yang tersinkron.
                    syncOfflineSalesInternal(refreshDashboardAfter = true)

                    refreshOfflineStatsOnly()

                    runCatching {
                        val currentVersion = BuildConfig.VERSION_NAME.trim()
                        val release = appUpdateRepository
                            .checkLatestRelease(currentVersion)
                            .getOrNull()
                        _state.update {
                            it.copy(
                                isUpToDate = release?.forceUpdate == false &&
                                    release.latestVersion.trim() == currentVersion,
                            )
                        }
                    }
                },
                onFailure = { e ->
                    loadOfflineDashboard(apiError = e.message ?: "Gagal memuat")
                },
            )
        }
    }

    private suspend fun refreshPpobBalanceInternal() {
        val ppobEnabled = _state.value.ppobAccessEnabled ||
            runCatching { authRepository.ppobAccess.first() }.getOrDefault(false)
        if (!ppobEnabled) {
            _state.update { it.copy(ppobBalance = null) }
            return
        }
        ppobRepository.balance().fold(
            onSuccess = { bal -> _state.update { it.copy(ppobBalance = bal, ppobAccessEnabled = true) } },
            onFailure = { _state.update { it.copy(ppobBalance = null) } },
        )
    }

    private suspend fun mergePpobIntoRecent(penjualan: List<PenjualanItemDto>) {
        val ppobEnabled = _state.value.ppobAccessEnabled ||
            runCatching { authRepository.ppobAccess.first() }.getOrDefault(false)
        if (!ppobEnabled) {
            _state.update {
                it.copy(
                    recentTransactions = penjualan
                        .filterNot { row -> row.isPpobTransaction() }
                        .map { row -> row.toDashboardRecentTx() }
                        .sortedByDescending { row -> row.sortKey }
                        .take(10),
                )
            }
            return
        }

        val ppobRows = ppobRepository.transactions(limit = 15, offset = 0)
            .getOrNull()
            ?.transactions
            .orEmpty()
            .map { it.toDashboardRecentTx() }

        val hotspotRows = penjualan
            .filterNot { it.isPpobTransaction() }
            .map { it.toDashboardRecentTx() }

        // Item penjualan yang terdeteksi PPOB (dari dashboard) — pakai bila punya ref_id.
        val penjualanPpob = penjualan
            .filter { it.isPpobTransaction() }
            .map { it.toDashboardRecentTx() }
            .filter { !it.ppobRefId.isNullOrBlank() }

        val merged = (hotspotRows + ppobRows + penjualanPpob)
            .distinctBy { it.key }
            .sortedByDescending { it.sortKey }
            .take(10)

        _state.update { it.copy(recentTransactions = merged, ppobAccessEnabled = true) }
    }

    fun openRecentReceipt(tx: DashboardRecentTx) {
        when (tx.kind) {
            DashboardRecentKind.Hotspot -> {
                val saleId = tx.hotspotSaleId
                if (saleId == null) {
                    setReceiptError("ID transaksi Hotspot tidak valid.")
                    return
                }
                downloadReceiptPdf(saleId)
            }
            DashboardRecentKind.Ppob -> {
                val refId = tx.ppobRefId
                if (refId.isNullOrBlank()) {
                    setReceiptError("Ref transaksi PPOB tidak tersedia.")
                    return
                }
                downloadPpobReceiptPdf(refId)
            }
        }
    }

    fun downloadPpobReceiptPdf(refId: String) {
        viewModelScope.launch {
            _state.update { it.copy(receiptLoading = true, receiptError = null, receiptUri = null) }
            ppobRepository.transactionStatus(refId).fold(
                onSuccess = { detail ->
                    runCatching {
                        val cacheDir = File(appContext.cacheDir, "receipts")
                        cacheDir.mkdirs()
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val safeRef = refId.replace(Regex("[^A-Za-z0-9_-]"), "_")
                        val file = File(cacheDir, "ppob-$safeRef-$stamp.pdf")
                        writePpobReceiptPdf(detail, file)
                        if (!file.isPdfContent()) {
                            error("File struk PPOB tidak valid.")
                        }
                        FileProvider.getUriForFile(
                            appContext,
                            "${appContext.packageName}.fileprovider",
                            file,
                        )
                    }.fold(
                        onSuccess = { uri ->
                            _state.update { it.copy(receiptLoading = false, receiptUri = uri) }
                        },
                        onFailure = { e ->
                            _state.update {
                                it.copy(
                                    receiptLoading = false,
                                    receiptError = e.message ?: "Gagal membuat struk PPOB",
                                )
                            }
                        },
                    )
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            receiptLoading = false,
                            receiptError = e.message
                                ?: "Gagal memuat detail transaksi PPOB untuk struk.",
                        )
                    }
                },
            )
        }
    }

    fun refreshPpobAccess() {
        viewModelScope.launch { refreshPpobAccessInternal() }
    }

    private suspend fun refreshPpobAccessInternal() {
        if (authRepository.isOfflineSession()) {
            _state.update { it.copy(ppobAccessEnabled = false) }
            return
        }
        ppobRepository.refreshPpobAccess().fold(
            onSuccess = { enabled ->
                _state.update { it.copy(ppobAccessEnabled = enabled) }
            },
            onFailure = {
                // Gagal refresh: tetap pakai cache lokal dari login.
            },
        )
    }

    private suspend fun loadOfflineDashboard(apiError: String?) {
        val stats = buildOfflineStats(offlineSaleRepository.allSales())
        _state.update {
            it.copy(
                loading = true,
                error = apiError,
                data = null,
                isOfflineMode = true,
                offlineStats = stats,
                ppobAccessEnabled = false,
            )
        }

        val insight = mikroTikClient.hotspotInsight()
        insight.fold(
            onSuccess = { h ->
                _state.update {
                    it.copy(
                        loading = false,
                        hotspotInsight = h,
                        hotspotError = null,
                        lastSyncAtMillis = System.currentTimeMillis(),
                    )
                }
            },
            onFailure = { e ->
                _state.update {
                    it.copy(
                        loading = false,
                        hotspotInsight = null,
                        hotspotError = e.message
                            ?: "Tidak dapat memuat insight MikroTik ${BuildConfig.MIKROTIK_HOST}",
                        lastSyncAtMillis = System.currentTimeMillis(),
                    )
                }
            },
        )
    }

    private suspend fun refreshOfflineStatsOnly() {
        val stats = buildOfflineStats(offlineSaleRepository.allSales())
        _state.update { it.copy(offlineStats = stats) }
    }

    fun syncOfflineSalesNow() {
        viewModelScope.launch {
            if (authRepository.isOfflineSession()) {
                _state.update {
                    it.copy(syncMessage = "Masih offline — sync menunggu koneksi ke server.")
                }
                OfflineSaleSyncWorker.enqueueNow(appContext)
                return@launch
            }
            syncOfflineSalesInternal(refreshDashboardAfter = true)
        }
    }

    private suspend fun syncOfflineSalesInternal(refreshDashboardAfter: Boolean) {
        val pending = offlineSaleRepository.pendingCount()
        if (pending == 0) {
            refreshOfflineStatsOnly()
            return
        }
        _state.update { it.copy(syncingOfflineSales = true, syncMessage = null) }
        val result = runCatching { offlineSaleRepository.syncPendingToServer() }
            .getOrElse { OfflineSyncResult(pending, 0, pending) }
        refreshOfflineStatsOnly()
        val msg = when {
            result.synced > 0 && result.failed == 0 ->
                "${result.synced} transaksi offline berhasil disinkron ke server."
            result.synced > 0 ->
                "${result.synced} tersinkron, ${result.failed} gagal. Akan dicoba lagi otomatis."
            result.failed > 0 ->
                "Gagal sync ${result.failed} transaksi. Periksa paket/device cache atau saldo."
            else -> null
        }
        _state.update { it.copy(syncingOfflineSales = false, syncMessage = msg) }

        if (refreshDashboardAfter && result.synced > 0 && !authRepository.isOfflineSession()) {
            sellerRepository.dashboard().getOrNull()?.let { d ->
                _state.update {
                    it.copy(
                        data = d,
                        isOfflineMode = false,
                        error = null,
                        lastSyncAtMillis = System.currentTimeMillis(),
                    )
                }
            }
            sellerRepository.profile().getOrNull()?.let { profile ->
                _state.update { it.copy(sellerProfile = profile) }
            }
        }
    }

    private fun buildOfflineStats(all: List<OfflineSaleRecord>): OfflineDashboardStats {
        val startOfDay = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun priceOf(r: OfflineSaleRecord): Double =
            r.sellingPrice?.filter { it.isDigit() || it == '.' }?.toDoubleOrNull() ?: 0.0

        val pending = all.filter {
            it.statusEnum() == OfflineSaleSyncStatus.PENDING ||
                it.statusEnum() == OfflineSaleSyncStatus.FAILED ||
                it.statusEnum() == OfflineSaleSyncStatus.SYNCING
        }
        val synced = all.filter { it.statusEnum() == OfflineSaleSyncStatus.SYNCED }
        val failed = all.filter { it.statusEnum() == OfflineSaleSyncStatus.FAILED }
        val today = all.filter { it.createdAtMillis >= startOfDay }

        return OfflineDashboardStats(
            pendingCount = pending.size,
            syncedCount = synced.size,
            failedCount = failed.size,
            totalOfflineCount = all.size,
            revenuePending = pending.sumOf { priceOf(it) },
            revenueToday = today.sumOf { priceOf(it) },
            trxToday = today.size,
            recent = all.sortedByDescending { it.createdAtMillis }.take(5),
        )
    }

    fun downloadReceiptPdf(saleId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(receiptLoading = true, receiptError = null, receiptUri = null) }
            val cacheDir = File(appContext.cacheDir, "receipts")
            cacheDir.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(cacheDir, "receipt-$saleId-$stamp.pdf")

            sellerRepository.receiptPdfToFile(saleId, file).fold(
                onSuccess = { f ->
                    if (!f.isPdfContent()) {
                        _state.update {
                            it.copy(
                                receiptLoading = false,
                                receiptError = "File bukti transaksi tidak valid (bukan PDF).",
                            )
                        }
                        return@fold
                    }
                    val uri = FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        f,
                    )
                    _state.update { it.copy(receiptLoading = false, receiptUri = uri) }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            receiptLoading = false,
                            receiptError = e.message ?: "Gagal mengunduh bukti transaksi",
                        )
                    }
                },
            )
        }
    }

    fun clearReceiptUri() {
        _state.update { it.copy(receiptUri = null) }
    }

    fun setReceiptError(message: String) {
        _state.update { it.copy(receiptError = message, receiptLoading = false) }
    }

    fun clearSyncMessage() {
        _state.update { it.copy(syncMessage = null) }
    }

    companion object {
        fun factory(
            repo: SellerRepository,
            appUpdateRepository: AppUpdateRepository,
            authRepository: AuthRepository,
            offlineSaleRepository: OfflineSaleRepository,
            mikroTikClient: MikroTikHotspotClient,
            ppobRepository: PpobRepository,
            context: Context,
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DashboardViewModel(
                    repo,
                    appUpdateRepository,
                    authRepository,
                    offlineSaleRepository,
                    mikroTikClient,
                    ppobRepository,
                    context.applicationContext,
                ) as T
        }
    }
}
