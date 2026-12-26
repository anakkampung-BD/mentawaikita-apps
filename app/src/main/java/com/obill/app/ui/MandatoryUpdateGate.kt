package com.obill.app.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.obill.app.AppContainer
import com.obill.app.BuildConfig
import com.obill.app.data.repository.AppReleaseInfo
import com.obill.app.data.repository.isNewerVersion
import com.obill.app.data.update.ApkUpdateDownloader
import com.obill.app.ui.components.AppUpdateDialog
import com.obill.app.ui.components.AppUpdateUiState
import com.obill.app.ui.theme.SplashBackground
import kotlinx.coroutines.launch

/**
 * Cek update wajib saat app dibuka — di level root agar tetap jalan
 * meski NavHost me-restore ke layar Main (tanpa lewat Splash).
 */
@Composable
fun MandatoryUpdateGate(
    container: AppContainer,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var checkNonce by remember { mutableIntStateOf(0) }
    var forceUpdateInfo by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var updateUiState by remember { mutableStateOf(AppUpdateUiState.Ready) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var updateError by remember { mutableStateOf<String?>(null) }

    fun resolveApkUrl(release: AppReleaseInfo): String? {
        release.updateUrl?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        val checkUrl = BuildConfig.UPDATE_CHECK_URL.trim()
        if (checkUrl.contains("updates/latest-version.txt")) {
            return checkUrl.replace("updates/latest-version.txt", "updates/app-release.apk")
        }
        if (checkUrl.contains("updates%2Flatest-version.txt")) {
            return checkUrl.replace("updates%2Flatest-version.txt", "updates%2Fapp-release.apk")
        }
        return null
    }

    fun startDownload(release: AppReleaseInfo) {
        val url = resolveApkUrl(release)
        if (url.isNullOrBlank()) {
            updateUiState = AppUpdateUiState.Error
            updateError = "Link unduh APK tidak tersedia."
            return
        }
        scope.launch {
            updateUiState = AppUpdateUiState.Downloading
            downloadProgress = 0
            updateError = null
            container.apkUpdateDownloader.downloadApk(url) { pct ->
                downloadProgress = pct
            }.fold(
                onSuccess = { file ->
                    updateUiState = AppUpdateUiState.Installing
                    when (container.apkUpdateDownloader.installApk(file)) {
                        ApkUpdateDownloader.InstallResult.Started -> Unit
                        ApkUpdateDownloader.InstallResult.NeedsInstallPermission -> {
                            updateUiState = AppUpdateUiState.Error
                            updateError =
                                "Izinkan pemasangan dari sumber ini di pengaturan, lalu ketuk Coba Lagi."
                        }
                    }
                },
                onFailure = { err ->
                    Log.w("ObillUpdate", "Unduh gagal", err)
                    updateUiState = AppUpdateUiState.Error
                    updateError = err.message ?: "Gagal mengunduh update."
                },
            )
        }
    }

    LaunchedEffect(checkNonce) {
        forceUpdateInfo = null
        updateUiState = AppUpdateUiState.Ready
        downloadProgress = 0
        updateError = null

        val currentVersion = BuildConfig.VERSION_NAME
        if (BuildConfig.UPDATE_CHECK_URL.isBlank()) {
            Log.w("ObillUpdate", "UPDATE_CHECK_URL kosong — cek update dilewati")
            return@LaunchedEffect
        }

        val updateResult = container.appUpdateRepository.checkLatestRelease(currentVersion)
        updateResult.onFailure { err ->
            Log.w("ObillUpdate", "Gagal cek versi: ${err.message}", err)
        }
        val release = updateResult.getOrNull()
        if (release != null &&
            isNewerVersion(release.latestVersion, currentVersion) &&
            release.forceUpdate
        ) {
            Log.i(
                "ObillUpdate",
                "Update wajib: current=$currentVersion latest=${release.latestVersion}",
            )
            forceUpdateInfo = release
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (forceUpdateInfo == null) {
            content()
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SplashBackground),
            )
        }

        forceUpdateInfo?.let { info ->
            AppUpdateDialog(
                release = info,
                currentVersion = BuildConfig.VERSION_NAME,
                uiState = updateUiState,
                downloadProgress = downloadProgress,
                errorMessage = updateError,
                onUpdateClick = { startDownload(info) },
                onRetryClick = {
                    updateUiState = AppUpdateUiState.Ready
                    downloadProgress = 0
                    updateError = null
                    startDownload(info)
                },
            )
        }
    }
}
