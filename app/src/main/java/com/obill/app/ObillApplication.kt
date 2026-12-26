package com.obill.app

import android.app.Application
import com.obill.app.data.sync.OfflineSaleSyncWorker
import com.obill.app.data.sync.PaketPriceSyncWorker

class ObillApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PaketPriceSyncWorker.enqueue(this)
        OfflineSaleSyncWorker.enqueuePeriodic(this)
    }
}
