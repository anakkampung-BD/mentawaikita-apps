package com.obill.app.feature.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obill.app.data.remote.ProfileData
import com.obill.app.data.remote.ProfilePhotoEncoder
import com.obill.app.data.remote.SaldoTopupHistoryData
import com.obill.app.data.repository.AuthRepository
import com.obill.app.data.repository.SellerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProfileUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: ProfileData? = null,
    val logoutLoading: Boolean = false,
    val topupLoading: Boolean = true,
    val topupError: String? = null,
    val topupHistory: SaldoTopupHistoryData? = null,
    /** Pesan dari envelope API (mis. tabel belum tersedia). */
    val topupApiMessage: String? = null,
    /** Form edit */
    val editName: String = "",
    val editHp: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val saveLoading: Boolean = false,
    val saveError: String? = null,
    val photoLoading: Boolean = false,
    val photoError: String? = null,
    val toastMessage: String? = null,
)

class ProfileViewModel(
    private val sellerRepository: SellerRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    saveError = null,
                    photoError = null,
                    topupLoading = true,
                    topupError = null,
                    topupHistory = null,
                    topupApiMessage = null,
                )
            }
            coroutineScope {
                val profileDef = async { sellerRepository.profile() }
                val topupDef = async { sellerRepository.saldoTopupHistory() }
                profileDef.await().fold(
                    onSuccess = { d ->
                        _state.update {
                            it.copy(
                                loading = false,
                                data = d,
                                editName = d.name.orEmpty(),
                                editHp = d.hp.orEmpty(),
                                currentPassword = "",
                                newPassword = "",
                            )
                        }
                    },
                    onFailure = { e ->
                        _state.update {
                            it.copy(loading = false, error = e.message ?: "Gagal")
                        }
                    },
                )
                topupDef.await().fold(
                    onSuccess = { env ->
                        _state.update {
                            it.copy(
                                topupLoading = false,
                                topupHistory = env.data,
                                topupApiMessage = env.message,
                            )
                        }
                    },
                    onFailure = { e ->
                        _state.update {
                            it.copy(
                                topupLoading = false,
                                topupError = e.message ?: "Gagal memuat riwayat top-up saldo",
                            )
                        }
                    },
                )
            }
        }
    }

    fun onEditNameChange(value: String) {
        _state.update { it.copy(editName = value, saveError = null) }
    }

    fun onEditHpChange(value: String) {
        _state.update { it.copy(editHp = value, saveError = null) }
    }

    fun onCurrentPasswordChange(value: String) {
        _state.update { it.copy(currentPassword = value, saveError = null) }
    }

    fun onNewPasswordChange(value: String) {
        _state.update { it.copy(newPassword = value, saveError = null) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun setPhotoError(message: String) {
        _state.update { it.copy(photoLoading = false, photoError = message) }
    }

    fun uploadProfilePhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(photoLoading = true, photoError = null) }
            val encoded = withContext(Dispatchers.IO) {
                runCatching { ProfilePhotoEncoder.encode(context.applicationContext, uri) }
            }
            encoded.fold(
                onSuccess = { photo ->
                    sellerRepository.updateProfilePhoto(
                        imageBytes = photo.bytes,
                        fileName = photo.fileName,
                        mimeType = photo.mimeType,
                    ).fold(
                        onSuccess = { result -> applyPhotoResult(result.data, result.message) },
                        onFailure = { e ->
                            _state.update {
                                it.copy(
                                    photoLoading = false,
                                    photoError = e.message ?: "Gagal mengunggah foto",
                                )
                            }
                        },
                    )
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            photoLoading = false,
                            photoError = e.message ?: "Gagal memproses foto",
                        )
                    }
                },
            )
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            _state.update { it.copy(photoLoading = true, photoError = null) }
            sellerRepository.removeProfilePhoto().fold(
                onSuccess = { result -> applyPhotoResult(result.data, result.message) },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            photoLoading = false,
                            photoError = e.message ?: "Gagal menghapus foto",
                        )
                    }
                },
            )
        }
    }

    private fun applyPhotoResult(data: ProfileData, message: String) {
        _state.update {
            it.copy(
                photoLoading = false,
                data = data,
                editName = data.name.orEmpty().ifBlank { it.editName },
                editHp = data.hp.orEmpty().ifBlank { it.editHp },
                toastMessage = message,
            )
        }
    }

    fun saveProfile() {
        viewModelScope.launch {
            val s = _state.value
            val original = s.data ?: return@launch

            val nameTrim = s.editName.trim()
            val hpTrim = s.editHp.trim()
            val newPass = s.newPassword
            val currentPass = s.currentPassword

            val nameChanged = nameTrim != original.name.orEmpty().trim()
            val hpChanged = hpTrim != original.hp.orEmpty().trim()
            val passwordChanged = newPass.isNotEmpty()

            if (!nameChanged && !hpChanged && !passwordChanged) {
                _state.update {
                    it.copy(saveError = "Tidak ada data yang diubah. Ubah nama, HP, atau password.")
                }
                return@launch
            }

            if (nameChanged) {
                if (nameTrim.isEmpty()) {
                    _state.update { it.copy(saveError = "Nama tidak boleh kosong.") }
                    return@launch
                }
                if (nameTrim.length > 128) {
                    _state.update { it.copy(saveError = "Nama maksimal 128 karakter.") }
                    return@launch
                }
            }

            if (hpChanged && !isValidHp(hpTrim)) {
                _state.update { it.copy(saveError = "Nomor HP tidak valid (8–20 digit).") }
                return@launch
            }

            if (passwordChanged) {
                if (currentPass.isEmpty()) {
                    _state.update {
                        it.copy(saveError = "Password lama (current_password) wajib diisi untuk mengganti password.")
                    }
                    return@launch
                }
                if (newPass.length < 6) {
                    _state.update { it.copy(saveError = "Password baru minimal 6 karakter.") }
                    return@launch
                }
                if (newPass == currentPass) {
                    _state.update {
                        it.copy(saveError = "Password baru tidak boleh sama dengan password lama.")
                    }
                    return@launch
                }
            }

            _state.update { it.copy(saveLoading = true, saveError = null) }

            sellerRepository.updateProfile(
                name = nameTrim.takeIf { nameChanged },
                hp = hpTrim.takeIf { hpChanged },
                password = newPass.takeIf { passwordChanged },
                currentPassword = currentPass.takeIf { passwordChanged },
            ).fold(
                onSuccess = { result ->
                    if (passwordChanged) {
                        authRepository.updateCachedPassword(newPass)
                    }
                    _state.update {
                        it.copy(
                            saveLoading = false,
                            data = result.data,
                            editName = result.data.name.orEmpty(),
                            editHp = result.data.hp.orEmpty(),
                            currentPassword = "",
                            newPassword = "",
                            toastMessage = result.message,
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            saveLoading = false,
                            saveError = e.message ?: "Gagal memperbarui profil",
                        )
                    }
                },
            )
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(logoutLoading = true) }
            authRepository.logout()
            _state.update { it.copy(logoutLoading = false) }
            onDone()
        }
    }

    companion object {
        private val HpPattern = Regex("^\\+?[0-9]{8,20}$")

        fun isValidHp(hp: String): Boolean =
            hp.isEmpty() || HpPattern.matches(hp)

        fun hasCustomPhoto(data: ProfileData?): Boolean = data?.hasCustomPhoto == true

        fun factory(
            sellerRepository: SellerRepository,
            authRepository: AuthRepository,
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ProfileViewModel(sellerRepository, authRepository) as T
        }
    }
}
