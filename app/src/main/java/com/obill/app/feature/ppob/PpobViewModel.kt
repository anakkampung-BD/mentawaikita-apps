package com.obill.app.feature.ppob

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obill.app.data.remote.PpobActionResponse
import com.obill.app.data.remote.PpobProductDto
import com.obill.app.data.remote.PpobSyncProductsResponse
import com.obill.app.data.remote.PpobTransactionDto
import com.obill.app.data.remote.formatSyncCountdownLabel
import com.obill.app.data.remote.parseSecondsFromWaitLabel
import com.obill.app.data.repository.PpobApiException
import com.obill.app.data.repository.PpobRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class PpobCmd(val apiValue: String, val label: String, val subtitle: String) {
    Prepaid("prepaid", "Prabayar", "Pulsa, data, token PLN, e-money"),
    Pasca("pasca", "Pascabayar", "Cek tagihan lalu bayar"),
}

/**
 * Wizard transaksi PPOB.
 * 1 Cmd → 2 Category → 3 Product → 4 Input → 5 Confirm → Result
 * History adalah cabang terpisah.
 */
enum class PpobStep {
    Cmd,
    Category,
    Product,
    Input,
    Confirm,
    Result,
    History,
}

data class PpobUiState(
    val step: PpobStep = PpobStep.Cmd,
    val cmd: PpobCmd? = null,
    val loadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val products: List<PpobProductDto> = emptyList(),
    val selectedKind: String? = null,
    val selectedBrand: String? = null,
    val searchQuery: String = "",
    val selectedProduct: PpobProductDto? = null,
    val customerNo: String = "",
    val submitting: Boolean = false,
    val submitError: String? = null,
    val result: PpobActionResponse? = null,
    val inquiry: JsonObject? = null,
    val inquiryRefId: String? = null,
    /** True setelah inquiry pascabayar sukses di langkah konfirmasi. */
    val inquiryReady: Boolean = false,
    /** Hasil cek nama PLN/DANA. */
    val customerName: String? = null,
    val nameCheckLabel: String? = null,
    val nameCheckFee: Double? = null,
    val nameCheckedCustomerNo: String? = null,
    val nameCheckConfirmed: Boolean = false,
    val nameChecking: Boolean = false,
    /** Saldo deposit Digiflazz (PPOB), bukan saldo seller hotspot. */
    val ppobBalance: Double? = null,
    val showLowPpobBalanceAlert: Boolean = false,
    val historyLoading: Boolean = false,
    val historyError: String? = null,
    val history: List<PpobTransactionDto> = emptyList(),
    val polling: Boolean = false,
    /** Error saat poll status transaksi (bukan gagalnya transaksi Digiflazz). */
    val pollError: String? = null,
    /** Sync katalog Digiflazz. */
    val syncCanSync: Boolean = true,
    val syncBusy: Boolean = false,
    val syncWaitLabel: String? = null,
    /** Sisa detik cooldown; UI countdown otomatis. */
    val syncCooldownRemainingSec: Int? = null,
    val syncLastAt: String? = null,
    val syncJobLabel: String? = null,
    val syncToastMessage: String? = null,
    val syncToastType: String? = null, // success | warning | error | info
) {
    fun needsNameCheck(): Boolean = selectedProduct?.needsNameCheck == true

    fun nameCheckReady(): Boolean =
        !customerName.isNullOrBlank() &&
            nameCheckedCustomerNo != null &&
            nameCheckedCustomerNo == customerNo.trim()

    fun canSubmitPrepaid(): Boolean =
        !needsNameCheck() || (nameCheckReady() && nameCheckConfirmed)
}

class PpobViewModel(
    private val ppobRepository: PpobRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PpobUiState())
    val state: StateFlow<PpobUiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var syncPollJob: Job? = null
    private var syncCountdownJob: Job? = null

    fun open() {
        pollJob?.cancel()
        syncPollJob?.cancel()
        syncCountdownJob?.cancel()
        _state.value = PpobUiState()
        checkPpobBalance()
        refreshSyncStatus()
    }

    fun dismissSyncToast() {
        _state.update { it.copy(syncToastMessage = null, syncToastType = null) }
    }

    fun refreshSyncStatus() {
        viewModelScope.launch {
            ppobRepository.syncProductsStatus().fold(
                onSuccess = { call -> applySyncStatusBody(call.body, toast = false) },
                onFailure = {
                    // Fallback ke sync_status lama bila sync_products belum ada.
                    ppobRepository.syncStatus().onSuccess { st ->
                        val waitSec = st.resolvedWaitSeconds()
                        val inCooldown = waitSec != null && waitSec > 0 && st.canSync == false
                        _state.update {
                            it.copy(
                                syncCanSync = st.canSync != false && !st.busy && !inCooldown,
                                syncBusy = st.busy,
                                syncWaitLabel = st.waitLabel,
                                syncCooldownRemainingSec = waitSec,
                                syncLastAt = st.resolvedLastSync(),
                                syncJobLabel = st.job?.message ?: st.job?.status,
                            )
                        }
                        if (st.busy || st.ui?.pollStatus == true) {
                            startSyncStatusPolling()
                        } else if (inCooldown) {
                            startSyncCountdown(waitSec!!)
                        }
                    }
                },
            )
        }
    }

    fun startProductSync() {
        if (_state.value.syncBusy) {
            startSyncStatusPolling()
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    syncBusy = true,
                    syncToastMessage = null,
                    syncToastType = null,
                    syncJobLabel = "Memulai sync…",
                )
            }
            ppobRepository.syncProductsStart().fold(
                onSuccess = { call -> handleSyncStartResult(call.httpCode, call.body) },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            syncBusy = false,
                            syncToastMessage = friendlyError(e),
                            syncToastType = "error",
                            syncJobLabel = null,
                        )
                    }
                },
            )
        }
    }

    private fun handleSyncStartResult(httpCode: Int, body: PpobSyncProductsResponse) {
        applySyncStatusBody(body, toast = true, httpCode = httpCode)
        when {
            body.shouldReloadCatalog() ||
                body.code.equals("SYNC_DONE", ignoreCase = true) ||
                (httpCode == 200 && body.success && !body.busy && !body.shouldPollStatus()) -> {
                syncCountdownJob?.cancel()
                _state.update {
                    it.copy(
                        syncBusy = false,
                        syncJobLabel = null,
                        syncCooldownRemainingSec = null,
                        syncCanSync = true,
                    )
                }
                if (_state.value.cmd != null) loadCatalog()
            }
            body.shouldPollStatus() || httpCode == 409 || body.code.equals("SYNC_BUSY", ignoreCase = true) -> {
                _state.update { it.copy(syncBusy = true) }
                startSyncStatusPolling()
            }
            httpCode == 429 || body.code.equals("SYNC_COOLDOWN", ignoreCase = true) -> {
                val waitSec = body.resolvedWaitSeconds()
                    ?: parseSecondsFromWaitLabel(body.waitLabel ?: body.message)
                _state.update {
                    it.copy(
                        syncBusy = false,
                        syncCanSync = false,
                        syncWaitLabel = body.waitLabel ?: body.message,
                        syncCooldownRemainingSec = waitSec,
                        syncJobLabel = null,
                    )
                }
                if (waitSec != null && waitSec > 0) startSyncCountdown(waitSec)
            }
            else -> {
                _state.update { it.copy(syncBusy = false, syncJobLabel = null) }
            }
        }
    }

    private fun applySyncStatusBody(
        body: PpobSyncProductsResponse,
        toast: Boolean,
        httpCode: Int? = null,
    ) {
        val code = body.code?.uppercase()
        val waitSec = body.resolvedWaitSeconds()
        val inCooldown = code == "SYNC_COOLDOWN" ||
            httpCode == 429 ||
            (waitSec != null && waitSec > 0 && body.canSync == false)
        val toastType = when {
            !toast -> null
            httpCode == 429 || code == "SYNC_COOLDOWN" -> "warning"
            httpCode == 409 || code == "SYNC_BUSY" -> "info"
            code == "SYNC_DONE" || body.shouldReloadCatalog() -> "success"
            httpCode == 503 || code == "DIGIFLAZZ_NOT_READY" ||
                httpCode == 400 || code == "SYNC_FAILED" -> "error"
            else -> body.resolvedToastType()
        }
        val toastMsg = if (toast) {
            val base = body.message?.takeIf { it.isNotBlank() } ?: defaultSyncMessage(code)
            val wait = when {
                waitSec != null && waitSec > 0 -> formatSyncCountdownLabel(waitSec)
                else -> body.waitLabel?.takeIf { it.isNotBlank() }
            }
            if (toastType == "warning" && wait != null && !base.contains(wait)) {
                "$base ($wait)"
            } else {
                base
            }
        } else {
            null
        }
        _state.update {
            it.copy(
                syncCanSync = body.canSync != false && !body.busy && !inCooldown,
                syncBusy = body.busy || body.shouldPollStatus(),
                syncWaitLabel = body.waitLabel,
                syncCooldownRemainingSec = if (inCooldown) waitSec else null,
                syncLastAt = body.resolvedLastSync() ?: it.syncLastAt,
                syncJobLabel = body.job?.message
                    ?: body.job?.status
                    ?: if (body.busy) "Sedang sync…" else it.syncJobLabel,
                syncToastMessage = toastMsg ?: it.syncToastMessage,
                syncToastType = toastType ?: it.syncToastType,
            )
        }
        if (inCooldown && waitSec != null && waitSec > 0 && !body.busy) {
            startSyncCountdown(waitSec)
        } else if (!inCooldown) {
            syncCountdownJob?.cancel()
        }
    }

    private fun startSyncCountdown(totalSeconds: Int) {
        syncCountdownJob?.cancel()
        val start = totalSeconds.coerceAtLeast(1)
        syncCountdownJob = viewModelScope.launch {
            var remaining = start
            while (remaining > 0) {
                _state.update {
                    it.copy(
                        syncCanSync = false,
                        syncCooldownRemainingSec = remaining,
                        syncWaitLabel = formatSyncCountdownLabel(remaining),
                    )
                }
                delay(1000)
                remaining--
            }
            _state.update {
                it.copy(
                    syncCanSync = !it.syncBusy,
                    syncCooldownRemainingSec = null,
                    syncWaitLabel = null,
                    syncToastMessage = "Cooldown selesai. Silakan sync produk lagi.",
                    syncToastType = "success",
                )
            }
            // Sinkronkan ulang status dari server setelah countdown habis.
            refreshSyncStatus()
        }
    }

    private fun defaultSyncMessage(code: String?): String = when (code) {
        "SYNC_DONE" -> "Sync produk selesai."
        "SYNC_BUSY" -> "Sync sedang berjalan."
        "SYNC_COOLDOWN" -> "Sync masih cooldown."
        "SYNC_FAILED" -> "Sync produk gagal."
        "DIGIFLAZZ_NOT_READY" -> "Digiflazz belum siap."
        else -> "Sync produk."
    }

    private fun startSyncStatusPolling() {
        syncPollJob?.cancel()
        syncPollJob = viewModelScope.launch {
            _state.update { it.copy(syncBusy = true) }
            repeat(60) {
                delay(2500)
                val call = ppobRepository.syncProductsStatus().getOrNull() ?: return@repeat
                val body = call.body
                val done = body.shouldReloadCatalog() ||
                    body.code.equals("SYNC_DONE", ignoreCase = true) ||
                    (!body.busy && !body.shouldPollStatus() && body.success)
                val failed = body.code.equals("SYNC_FAILED", ignoreCase = true) ||
                    call.httpCode == 400
                applySyncStatusBody(body, toast = done || failed, httpCode = call.httpCode)
                if (done) {
                    _state.update { it.copy(syncBusy = false, syncJobLabel = null, syncCanSync = true) }
                    if (_state.value.cmd != null) loadCatalog()
                    return@launch
                }
                if (failed) {
                    _state.update { it.copy(syncBusy = false, syncJobLabel = null) }
                    return@launch
                }
                if (body.code.equals("SYNC_COOLDOWN", ignoreCase = true) || call.httpCode == 429) {
                    val waitSec = body.resolvedWaitSeconds()
                        ?: parseSecondsFromWaitLabel(body.waitLabel ?: body.message)
                    _state.update {
                        it.copy(
                            syncBusy = false,
                            syncCanSync = false,
                            syncWaitLabel = body.waitLabel ?: body.message,
                            syncCooldownRemainingSec = waitSec,
                            syncJobLabel = null,
                        )
                    }
                    if (waitSec != null && waitSec > 0) startSyncCountdown(waitSec)
                    return@launch
                }
            }
            _state.update {
                it.copy(
                    syncBusy = false,
                    syncToastMessage = "Sync masih berjalan. Coba periksa lagi nanti.",
                    syncToastType = "warning",
                    syncJobLabel = null,
                )
            }
        }
    }

    /** Cek saldo Digiflazz; alert jika &lt; Rp 50.000. */
    fun checkPpobBalance() {
        viewModelScope.launch {
            ppobRepository.balance().fold(
                onSuccess = { bal ->
                    _state.update {
                        it.copy(
                            ppobBalance = bal,
                            showLowPpobBalanceAlert = bal < PPOB_LOW_BALANCE_THRESHOLD,
                        )
                    }
                },
                onFailure = {
                    // Gagal cek saldo tidak memblokir transaksi; modal tetap bisa dipakai.
                    _state.update {
                        it.copy(ppobBalance = null, showLowPpobBalanceAlert = false)
                    }
                },
            )
        }
    }

    fun dismissLowPpobBalanceAlert() {
        _state.update { it.copy(showLowPpobBalanceAlert = false) }
    }

    /** Indeks wizard 1..5 (History/Result di luar indikator). */
    fun wizardIndex(step: PpobStep = _state.value.step): Int = when (step) {
        PpobStep.Cmd -> 1
        PpobStep.Category -> 2
        PpobStep.Product -> 3
        PpobStep.Input -> 4
        PpobStep.Confirm -> 5
        PpobStep.Result, PpobStep.History -> 0
    }

    fun goBack() {
        when (_state.value.step) {
            PpobStep.Category -> {
                _state.update {
                    it.copy(
                        step = PpobStep.Cmd,
                        selectedKind = null,
                        selectedBrand = null,
                        searchQuery = "",
                        selectedProduct = null,
                        products = emptyList(),
                        catalogError = null,
                        submitError = null,
                    )
                }
            }
            PpobStep.Product -> {
                _state.update {
                    it.copy(
                        step = PpobStep.Category,
                        selectedProduct = null,
                        selectedBrand = null,
                        searchQuery = "",
                        selectedKind = null,
                        submitError = null,
                    )
                }
            }
            PpobStep.Input -> {
                _state.update {
                    it.copy(
                        step = PpobStep.Product,
                        selectedProduct = null,
                        customerNo = "",
                        submitError = null,
                    )
                }
            }
            PpobStep.Confirm -> {
                _state.update {
                    it.copy(
                        step = PpobStep.Input,
                        submitError = null,
                        inquiry = null,
                        inquiryRefId = null,
                        inquiryReady = false,
                        result = null,
                        // Kembali ke isi nomor → wajib cek nama ulang jika nomor berubah.
                        nameCheckConfirmed = false,
                    )
                }
            }
            PpobStep.Result -> newTransaction()
            PpobStep.History -> backFromHistory()
            PpobStep.Cmd -> Unit
        }
    }

    /** Pilih Prabayar/Pascabayar → muat katalog → ke halaman kategori. */
    fun selectCmd(cmd: PpobCmd) {
        _state.update {
            it.copy(
                cmd = cmd,
                selectedKind = null,
                selectedBrand = null,
                searchQuery = "",
                selectedProduct = null,
                customerNo = "",
                submitError = null,
                inquiry = null,
                inquiryRefId = null,
                inquiryReady = false,
                result = null,
                products = emptyList(),
                catalogError = null,
                step = PpobStep.Category,
            )
        }
        loadCatalog()
    }

    /** Pilih kategori → ke daftar produk kategori itu. */
    fun selectKind(kind: String) {
        _state.update {
            it.copy(
                selectedKind = kind,
                selectedBrand = null,
                searchQuery = "",
                selectedProduct = null,
                submitError = null,
                step = PpobStep.Product,
            )
        }
    }

    fun setBrand(brand: String?) {
        _state.update { it.copy(selectedBrand = brand) }
    }

    fun setSearch(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun loadCatalog() {
        val cmd = _state.value.cmd ?: return
        viewModelScope.launch {
            _state.update { it.copy(loadingCatalog = true, catalogError = null) }
            ppobRepository.catalog(cmd = cmd.apiValue).fold(
                onSuccess = { list ->
                    _state.update {
                        it.copy(
                            loadingCatalog = false,
                            products = list,
                            catalogError = if (list.isEmpty()) "Belum ada produk aktif." else null,
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            loadingCatalog = false,
                            products = emptyList(),
                            catalogError = e.message ?: "Gagal memuat katalog",
                        )
                    }
                },
            )
        }
    }

    fun selectProduct(product: PpobProductDto) {
        _state.update {
            it.copy(
                selectedProduct = product,
                customerNo = "",
                submitError = null,
                inquiry = null,
                inquiryRefId = null,
                inquiryReady = false,
                result = null,
                customerName = null,
                nameCheckLabel = product.nameCheckLabel,
                nameCheckFee = product.nameCheckFee,
                nameCheckedCustomerNo = null,
                nameCheckConfirmed = false,
                nameChecking = false,
                step = PpobStep.Input,
            )
        }
    }

    fun setCustomerNo(value: String) {
        val filtered = value.filter { ch -> ch.isDigit() || ch == '+' }
        _state.update {
            val invalidate = it.nameCheckedCustomerNo != null &&
                filtered.trim() != it.nameCheckedCustomerNo
            it.copy(
                customerNo = filtered,
                submitError = null,
                customerName = if (invalidate) null else it.customerName,
                nameCheckedCustomerNo = if (invalidate) null else it.nameCheckedCustomerNo,
                nameCheckConfirmed = if (invalidate) false else it.nameCheckConfirmed,
            )
        }
    }

    fun continueFromInput() {
        val customerNo = _state.value.customerNo.trim()
        val cmd = _state.value.cmd ?: return
        val product = _state.value.selectedProduct ?: return
        val needsName = _state.value.needsNameCheck()
        val minLen = when {
            needsName -> 10
            cmd == PpobCmd.Pasca -> 4
            else -> 6
        }
        if (customerNo.length < minLen) {
            _state.update {
                it.copy(
                    submitError = when {
                        needsName -> "Nomor minimal 10 digit."
                        cmd == PpobCmd.Pasca -> "ID pelanggan belum lengkap."
                        else -> "Nomor tujuan belum lengkap."
                    },
                )
            }
            return
        }

        if (!needsName) {
            _state.update {
                it.copy(
                    step = PpobStep.Confirm,
                    submitError = null,
                    inquiry = null,
                    inquiryRefId = null,
                    inquiryReady = false,
                    result = null,
                )
            }
            return
        }

        // PLN / DANA: cek nama otomatis saat Lanjut, lalu buka konfirmasi.
        viewModelScope.launch {
            _state.update {
                it.copy(
                    nameChecking = true,
                    submitError = null,
                    nameCheckConfirmed = false,
                    customerName = null,
                    nameCheckedCustomerNo = null,
                )
            }
            runCekNamaWithRetry(
                buyerSkuCode = product.buyerSkuCode,
                customerNo = customerNo,
                productName = product.productName,
            ).fold(
                onSuccess = { res ->
                    _state.update {
                        it.copy(
                            nameChecking = false,
                            customerName = res.customerName,
                            nameCheckedCustomerNo = res.customerNo?.trim() ?: customerNo,
                            nameCheckLabel = res.nameCheckLabel ?: product.nameCheckLabel,
                            nameCheckFee = res.nameCheckFee ?: product.nameCheckFee,
                            nameCheckConfirmed = true,
                            step = PpobStep.Confirm,
                            submitError = null,
                            inquiry = null,
                            inquiryRefId = null,
                            inquiryReady = false,
                            result = null,
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            nameChecking = false,
                            customerName = null,
                            nameCheckedCustomerNo = null,
                            nameCheckConfirmed = false,
                            submitError = friendlyError(e),
                        )
                    }
                },
            )
        }
    }

    fun cekNama() {
        val product = _state.value.selectedProduct ?: return
        if (!product.needsNameCheck) {
            _state.update { it.copy(submitError = "Produk ini tidak memerlukan cek nama.") }
            return
        }
        val customerNo = _state.value.customerNo.trim()
        if (customerNo.length < 10) {
            _state.update { it.copy(submitError = "Nomor minimal 10 digit.") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    nameChecking = true,
                    submitError = null,
                    nameCheckConfirmed = false,
                )
            }
            runCekNamaWithRetry(
                buyerSkuCode = product.buyerSkuCode,
                customerNo = customerNo,
                productName = product.productName,
            ).fold(
                onSuccess = { res ->
                    _state.update {
                        it.copy(
                            nameChecking = false,
                            customerName = res.customerName,
                            nameCheckedCustomerNo = res.customerNo?.trim() ?: customerNo,
                            nameCheckLabel = res.nameCheckLabel ?: product.nameCheckLabel,
                            nameCheckFee = res.nameCheckFee ?: product.nameCheckFee,
                            nameCheckConfirmed = true,
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            nameChecking = false,
                            customerName = null,
                            nameCheckedCustomerNo = null,
                            nameCheckConfirmed = false,
                            submitError = friendlyError(e),
                        )
                    }
                },
            )
        }
    }

    private suspend fun runCekNamaWithRetry(
        buyerSkuCode: String,
        customerNo: String,
        productName: String?,
        maxAttempts: Int = 4,
    ): Result<com.obill.app.data.remote.PpobCekNamaResponse> {
        var lastError: Throwable? = null
        repeat(maxAttempts) { attempt ->
            val result = ppobRepository.cekNama(
                buyerSkuCode = buyerSkuCode,
                customerNo = customerNo,
                productName = productName,
            )
            val success = result.getOrNull()
            if (success != null) return Result.success(success)

            val err = result.exceptionOrNull()
            lastError = err
            val code = (err as? PpobApiException)?.code
            val pending = code.equals("NAME_CHECK_PENDING", ignoreCase = true) ||
                err?.message.orEmpty().contains("pending", ignoreCase = true)
            if (!pending || attempt == maxAttempts - 1) {
                return Result.failure(err ?: Exception("Cek nama gagal"))
            }
            delay(2000)
        }
        return Result.failure(lastError ?: Exception("Cek nama gagal"))
    }

    fun clearNameCheckForEdit() {
        _state.update {
            it.copy(
                step = PpobStep.Input,
                nameCheckConfirmed = false,
                submitError = null,
            )
        }
    }

    fun showHistory() {
        _state.update { it.copy(step = PpobStep.History) }
        loadHistory()
    }

    fun backFromHistory() {
        _state.update {
            it.copy(step = PpobStep.Cmd, historyError = null)
        }
    }

    fun loadHistory() {
        viewModelScope.launch {
            _state.update { it.copy(historyLoading = true, historyError = null) }
            ppobRepository.transactions(limit = 30, offset = 0).fold(
                onSuccess = { res ->
                    _state.update {
                        it.copy(historyLoading = false, history = res.transactions)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            historyLoading = false,
                            historyError = e.message ?: "Gagal memuat riwayat",
                        )
                    }
                },
            )
        }
    }

    fun submitPrepaid() {
        val product = _state.value.selectedProduct ?: return
        val customerNo = _state.value.customerNo.trim()
        if (!_state.value.canSubmitPrepaid()) {
            _state.update {
                it.copy(submitError = "Konfirmasi nama pelanggan dulu sebelum bayar.")
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, submitError = null) }
            ppobRepository.topup(
                buyerSkuCode = product.buyerSkuCode,
                customerNo = customerNo,
                productName = product.productName,
            ).fold(
                onSuccess = { res ->
                    _state.update {
                        it.copy(
                            submitting = false,
                            result = res,
                            step = PpobStep.Result,
                        )
                    }
                    maybeStartPolling(res.transaction)
                    checkPpobBalance()
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(submitting = false, submitError = friendlyError(e))
                    }
                },
            )
        }
    }

    fun submitInquiry() {
        val product = _state.value.selectedProduct ?: return
        val customerNo = _state.value.customerNo.trim()
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, submitError = null) }
            ppobRepository.inquiry(
                buyerSkuCode = product.buyerSkuCode,
                customerNo = customerNo,
                productName = product.productName,
            ).fold(
                onSuccess = { res ->
                    val refId = res.refId ?: res.transaction?.refId.orEmpty()
                    if (refId.isBlank()) {
                        _state.update {
                            it.copy(
                                submitting = false,
                                submitError = "ref_id inquiry kosong dari server.",
                            )
                        }
                        return@fold
                    }
                    _state.update {
                        it.copy(
                            submitting = false,
                            inquiry = res.inquiry,
                            inquiryRefId = refId,
                            result = res,
                            inquiryReady = true,
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(submitting = false, submitError = friendlyError(e))
                    }
                },
            )
        }
    }

    fun payPasca() {
        val product = _state.value.selectedProduct ?: return
        val refId = _state.value.inquiryRefId.orEmpty()
        val customerNo = _state.value.customerNo.trim()
        if (refId.isBlank()) {
            _state.update { it.copy(submitError = "Inquiry belum tersedia.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, submitError = null) }
            ppobRepository.payPasca(
                refId = refId,
                buyerSkuCode = product.buyerSkuCode,
                customerNo = customerNo,
            ).fold(
                onSuccess = { res ->
                    _state.update {
                        it.copy(
                            submitting = false,
                            result = res,
                            step = PpobStep.Result,
                        )
                    }
                    maybeStartPolling(res.transaction)
                    checkPpobBalance()
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(submitting = false, submitError = friendlyError(e))
                    }
                },
            )
        }
    }

    fun confirmAction() {
        when (_state.value.cmd) {
            PpobCmd.Prepaid -> {
                val st = _state.value
                when {
                    st.needsNameCheck() && !st.canSubmitPrepaid() -> {
                        _state.update {
                            it.copy(submitError = "Nama pelanggan belum terverifikasi. Kembali dan coba lagi.")
                        }
                    }
                    else -> submitPrepaid()
                }
            }
            PpobCmd.Pasca -> {
                if (_state.value.inquiryReady) payPasca()
                else submitInquiry()
            }
            null -> Unit
        }
    }

    fun newTransaction() {
        pollJob?.cancel()
        // Jangan batalkan syncPollJob — sync katalog boleh lanjut di latar.
        _state.update {
            it.copy(
                step = PpobStep.Cmd,
                cmd = null,
                selectedKind = null,
                selectedProduct = null,
                customerNo = "",
                submitError = null,
                inquiry = null,
                inquiryRefId = null,
                inquiryReady = false,
                result = null,
                submitting = false,
                polling = false,
                selectedBrand = null,
                searchQuery = "",
                products = emptyList(),
                catalogError = null,
                showLowPpobBalanceAlert = false,
                customerName = null,
                nameCheckLabel = null,
                nameCheckFee = null,
                nameCheckedCustomerNo = null,
                nameCheckConfirmed = false,
                nameChecking = false,
            )
        }
        checkPpobBalance()
        refreshSyncStatus()
    }

    fun refreshTransactionResult() {
        val refId = _state.value.result?.transaction?.refId
            ?: _state.value.result?.refId
            ?: return
        if (refId.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(polling = true, pollError = null) }
            ppobRepository.transactionStatus(refId).fold(
                onSuccess = { latest ->
                    applyPolledTransaction(latest)
                    if (!isPpobPending(latest)) {
                        checkPpobBalance()
                    } else {
                        maybeStartPolling(latest)
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            polling = false,
                            pollError = e.message
                                ?: "Gagal cek status transaksi. Endpoint detail bermasalah di server.",
                        )
                    }
                },
            )
        }
    }

    private fun applyPolledTransaction(latest: PpobTransactionDto) {
        _state.update { st ->
            val current = st.result
            val settled = !isPpobPending(latest)
            st.copy(
                polling = !settled,
                pollError = null,
                result = current?.copy(
                    success = latest.isSuccess || isPpobSuccess(latest),
                    message = latest.message ?: current.message,
                    transaction = latest,
                ) ?: PpobActionResponse(
                    success = isPpobSuccess(latest),
                    message = latest.message,
                    transaction = latest,
                ),
            )
        }
    }

    private fun maybeStartPolling(tx: PpobTransactionDto?) {
        val refId = tx?.refId.orEmpty()
        if (refId.isBlank() || !isPpobPending(tx)) return

        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            _state.update { it.copy(polling = true, pollError = null) }
            // App TIDAK menerima webhook Digiflazz. Status final di-poll dari server.
            var consecutiveFails = 0
            repeat(48) {
                delay(3000)
                val result = ppobRepository.transactionStatus(refId)
                val latest = result.getOrNull()
                if (latest == null) {
                    consecutiveFails++
                    if (consecutiveFails >= 3) {
                        _state.update {
                            it.copy(
                                pollError = result.exceptionOrNull()?.message
                                    ?: "Server gagal mengembalikan status transaksi (cek endpoint detail).",
                            )
                        }
                    }
                    return@repeat
                }
                consecutiveFails = 0
                val settled = !isPpobPending(latest)
                applyPolledTransaction(latest)
                if (settled) {
                    checkPpobBalance()
                    return@launch
                }
            }
            _state.update {
                it.copy(
                    polling = false,
                    pollError = it.pollError
                        ?: "Status masih Pending. Callback Digiflazz mungkin sudah di server, tapi app belum bisa membaca detail transaksi.",
                )
            }
        }
    }

    private fun friendlyError(e: Throwable): String {
        val code = (e as? PpobApiException)?.code
        val serverMsg = e.message?.trim().orEmpty()
        // Untuk cek nama: tampilkan alasan Digiflazz/server apa adanya.
        if (
            code.equals("NAME_CHECK_FAILED", ignoreCase = true) ||
            code.equals("NAME_CHECK_PENDING", ignoreCase = true) ||
            code.equals("NAME_CHECK_PRODUCT_MISSING", ignoreCase = true) ||
            code.equals("NAME_CHECK_NOT_REQUIRED", ignoreCase = true) ||
            code.equals("INVALID_CUSTOMER_NO", ignoreCase = true)
        ) {
            if (serverMsg.isNotBlank()) return serverMsg
        }
        return when (code) {
            "INSUFFICIENT_BALANCE" -> "Saldo PPOB tidak cukup (bukan saldo hotspot)."
            "NO_SELL_PRICE" -> "Harga jual belum diatur admin."
            "PRODUCT_INACTIVE" -> "Produk nonaktif."
            "UNAUTHORIZED" -> "Sesi berakhir. Login ulang."
            "DIGIFLAZZ_NOT_READY" -> "Layanan Digiflazz belum siap."
            "PPOB_ACCESS_DENIED" -> "Akses PPOB tidak aktif. Hubungi admin."
            "INVALID_CUSTOMER_NO" -> "Nomor pelanggan terlalu pendek (min. 10 digit)."
            "NAME_CHECK_NOT_REQUIRED" -> "Produk ini tidak perlu cek nama."
            "NAME_CHECK_PRODUCT_MISSING" ->
                "SKU cek nama Digiflazz belum tersedia. Sync katalog di admin."
            "NAME_CHECK_FAILED" -> "Cek nama gagal / nama tidak ditemukan."
            "NAME_CHECK_PENDING" -> "Cek nama masih diproses. Coba lagi sebentar."
            else -> serverMsg.ifBlank { "Terjadi kesalahan." }
        }
    }

    companion object {
        const val WIZARD_STEPS = 5
        const val PPOB_LOW_BALANCE_THRESHOLD = 50_000.0

        fun factory(
            ppobRepository: PpobRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PpobViewModel(ppobRepository) as T
            }
        }
    }
}

enum class PpobOutcome {
    Success,
    Pending,
    Failed,
}

fun resolvePpobOutcome(tx: PpobTransactionDto?): PpobOutcome {
    if (tx == null) return PpobOutcome.Pending
    val status = tx.status?.trim().orEmpty()
    val rc = tx.rc?.trim().orEmpty()
    val statusLower = status.lowercase()

    // Kontrak API: sukses bila is_success == true ATAU status == "Sukses".
    if (tx.isSuccess || statusLower == "sukses" || statusLower == "success") {
        return PpobOutcome.Success
    }
    if (
        statusLower == "pending" ||
        statusLower == "process" ||
        statusLower == "proses" ||
        statusLower == "inquiry" ||
        rc == "39"
    ) {
        return PpobOutcome.Pending
    }
    if (
        statusLower.contains("gagal") ||
        statusLower.contains("fail") ||
        statusLower == "error" ||
        (rc.isNotBlank() && rc != "00" && rc != "39")
    ) {
        return PpobOutcome.Failed
    }
    // RC 00 tanpa status eksplisit → sukses; selain itu pending bila status kosong.
    if (rc == "00") return PpobOutcome.Success
    return if (status.isBlank()) PpobOutcome.Pending else PpobOutcome.Failed
}

fun isPpobSuccess(tx: PpobTransactionDto?): Boolean = resolvePpobOutcome(tx) == PpobOutcome.Success

fun isPpobPending(tx: PpobTransactionDto?): Boolean = resolvePpobOutcome(tx) == PpobOutcome.Pending

fun isPpobFailed(tx: PpobTransactionDto?): Boolean = resolvePpobOutcome(tx) == PpobOutcome.Failed

fun ppobFailureReason(tx: PpobTransactionDto?, fallback: String? = null): String {
    val message = tx?.message?.trim().orEmpty()
        .ifBlank { fallback?.trim().orEmpty() }
    if (message.isNotBlank()) return message
    val rc = tx?.rc?.trim().orEmpty()
    if (rc.isNotBlank() && rc != "00" && rc != "39") {
        return "Transaksi ditolak (RC $rc)."
    }
    return "Transaksi gagal diproses."
}

fun PpobProductDto.resolvedKind(): String {
    val raw = (productKind ?: productCategory ?: category ?: "general").lowercase()
    return when {
        raw.contains("pulsa") -> "pulsa"
        raw.contains("data") -> "data"
        raw.contains("pln") -> "pln"
        raw.contains("emoney") || raw.contains("e-money") || raw.contains("e_wallet") -> "emoney"
        raw.contains("game") -> "games"
        raw.contains("pasca") || raw.contains("pascabayar") -> "pascabayar"
        raw.contains("tv") -> "tv"
        raw.contains("gas") -> "gas"
        else -> raw.ifBlank { "general" }
    }
}

fun PpobProductDto.resolvedBrand(): String =
    (productBrand ?: brand ?: "Lainnya").trim().ifBlank { "Lainnya" }

fun kindLabel(kind: String): String = when (kind.lowercase()) {
    "pulsa" -> "Pulsa"
    "data" -> "Data"
    "pln" -> "PLN"
    "emoney" -> "E-Money"
    "game", "games" -> "Game"
    "pascabayar" -> "Pascabayar"
    "tv" -> "TV"
    "gas" -> "Gas"
    else -> kind.replaceFirstChar { it.uppercase() }
}

fun formatRp(value: Double?): String {
    if (value == null) return "-"
    return "Rp " + "%,.0f".format(java.util.Locale("id", "ID"), value).replace(',', '.')
}

fun inquiryField(inquiry: JsonObject?, vararg keys: String): String? {
    if (inquiry == null) return null
    for (key in keys) {
        val el = inquiry[key] ?: continue
        val text = el.jsonPrimitive.contentOrNull?.trim()
        if (!text.isNullOrBlank()) return text
    }
    return null
}

fun stepTitle(step: PpobStep): String = when (step) {
    PpobStep.Cmd -> "Pilih tipe"
    PpobStep.Category -> "Pilih kategori"
    PpobStep.Product -> "Pilih produk"
    PpobStep.Input -> "Isi nomor"
    PpobStep.Confirm -> "Konfirmasi"
    PpobStep.Result -> "Hasil transaksi"
    PpobStep.History -> "Riwayat PPOB"
}
