package com.obill.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.obill.app.ObillApplication
import java.util.concurrent.TimeUnit

/**
 * Sinkronisasi berkala daftar paket/harga dari API ke cache lokal.
 * Interval: 6 jam (minimum WorkManager untuk periodic ≈ 15 menit).
 */
class PaketPriceSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ObillApplication ?: return Result.success()
        val container = app.container
        if (container.authRepository.isOfflineSession()) return Result.success()
        return container.sellerRepository.refreshPaketCache().fold(
            onSuccess = { Result.success() },
            onFailure = {
                // Soft-fail: cache lama tetap dipakai; coba lagi di siklus berikutnya.
                Result.success()
            },
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "obill_paket_price_sync"

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<PaketPriceSyncWorker>(
                6,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
