package com.stative.mailbloom

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.Configuration
import com.stative.mailbloom.sync.ForegroundPush
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * [Configuration.Provider] is required so WorkManager builds [MailSyncWorker] through Hilt
 * (via [HiltWorkerFactory]) instead of its default no-arg reflection — without this,
 * `MailSyncWorker`'s constructor-injected `SyncRepository` would have no way to be supplied
 * when WorkManager instantiates it on its own.
 */
@HiltAndroidApp
class MailApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var foregroundPush: ForegroundPush

    override fun onCreate() {
        super.onCreate()
        // The process lifecycle, so a rotation does not reconnect.
        val process = ProcessLifecycleOwner.get()
        process.lifecycleScope.launch {
            process.repeatOnLifecycle(Lifecycle.State.STARTED) { foregroundPush.watch() }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
