package com.obill.app

import android.content.Context
import com.obill.app.data.local.DeviceCacheStore
import com.obill.app.data.local.FeatureAccessStore
import com.obill.app.data.local.LocalCredentialStore
import com.obill.app.data.local.OfflineSaleOutboxStore
import com.obill.app.data.local.PaketPriceCacheStore
import com.obill.app.data.local.TokenStore
import com.obill.app.data.mikrotik.MikroTikHotspotClient
import com.obill.app.data.remote.NetworkModule
import com.obill.app.data.repository.AppUpdateRepository
import com.obill.app.data.repository.AuthRepository
import com.obill.app.data.repository.OfflineSaleRepository
import com.obill.app.data.repository.PpobRepository
import com.obill.app.data.repository.QuotaRepository
import com.obill.app.data.repository.RemoteAppUpdateRepository
import com.obill.app.data.repository.SellerRepository
import com.obill.app.data.update.ApkUpdateDownloader

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tokenStore = TokenStore(appContext)
    val tokenHolder = TokenHolder()
    val localCredentialStore = LocalCredentialStore(appContext)
    val featureAccessStore = FeatureAccessStore(appContext)

    private val networkModule = NetworkModule(
        baseUrl = BuildConfig.API_BASE_URL,
        tokenHolder = tokenHolder,
    )

    val paketPriceCacheStore = PaketPriceCacheStore(
        context = appContext,
        json = networkModule.json,
    )
    val deviceCacheStore = DeviceCacheStore(
        context = appContext,
        json = networkModule.json,
    )
    val offlineSaleOutboxStore = OfflineSaleOutboxStore(
        context = appContext,
        json = networkModule.json,
    )

    val sellerRepository = SellerRepository(
        networkModule.api,
        networkModule.json,
        paketPriceCache = paketPriceCacheStore,
        deviceCache = deviceCacheStore,
        downloadReceiptPdfFromReceiptUrl = networkModule::downloadReceiptPdfFromReceiptUrl,
        downloadReceiptPdfBySaleId = networkModule::downloadReceiptPdfBySaleId,
    )

    val offlineSaleRepository = OfflineSaleRepository(
        api = networkModule.api,
        outbox = offlineSaleOutboxStore,
        paketPriceCache = paketPriceCacheStore,
        deviceCache = deviceCacheStore,
    )

    val quotaRepository = QuotaRepository(
        api = networkModule.quotaApi,
        json = networkModule.json,
    )

    val ppobRepository = PpobRepository(
        api = networkModule.api,
        json = networkModule.json,
        featureAccessStore = featureAccessStore,
    )
    val authRepository = AuthRepository(
        api = networkModule.api,
        tokenStore = tokenStore,
        tokenHolder = tokenHolder,
        localCredentialStore = localCredentialStore,
        featureAccessStore = featureAccessStore,
    )

    /** Klien MikroTik lokal (transaksi hotspot saat API OBill down). */
    val mikroTikHotspotClient = MikroTikHotspotClient()

    /** Cek host API dapat dijangkau (splash, tanpa login). */
    suspend fun pingServer(): Result<Unit> = networkModule.pingServer()

    /**
     * Pengecekan release aplikasi untuk update wajib.
     * URL endpoint diambil dari BuildConfig.UPDATE_CHECK_URL.
     */
    val appUpdateRepository: AppUpdateRepository = RemoteAppUpdateRepository(
        updateCheckUrl = BuildConfig.UPDATE_CHECK_URL,
        updateCheckToken = BuildConfig.UPDATE_CHECK_TOKEN,
        fetchText = networkModule::fetchText,
    )

    val apkUpdateDownloader = ApkUpdateDownloader(appContext)
}
