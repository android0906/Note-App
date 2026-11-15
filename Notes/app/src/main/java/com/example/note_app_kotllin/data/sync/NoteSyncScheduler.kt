package com.example.note_app_kotllin.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteSyncScheduler @Inject constructor(@ApplicationContext context: Context) {
    private val workManager by lazy { WorkManager.getInstance(context) }
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun requestSync(userId: String, afterLocalChange: Boolean = false) {
        val policy = if (afterLocalChange) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
        val request = OneTimeWorkRequestBuilder<NoteSyncWorker>()
            .setInputData(workDataOf(NoteSyncWorker.USER_ID to userId))
            .setConstraints(online)
            .build()
        workManager.enqueueUniqueWork("notes-sync-$userId", policy, request)
    }

    fun requestStyleSync(userId: String, afterLocalChange: Boolean = false) {
        val policy = if (afterLocalChange) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
        val request = OneTimeWorkRequestBuilder<NoteSyncWorker>()
            .setInputData(workDataOf(NoteSyncWorker.USER_ID to userId, NoteSyncWorker.STYLE_ONLY to true))
            .setConstraints(online)
            .build()
        workManager.enqueueUniqueWork("user-style-sync-$userId", policy, request)
    }

    fun ensurePeriodicSync(userId: String) {
        val trigger = PeriodicWorkRequestBuilder<NoteSyncWorker>(15, TimeUnit.MINUTES)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .setInputData(workDataOf(NoteSyncWorker.USER_ID to userId, NoteSyncWorker.PERIODIC to true))
            .setConstraints(online)
            .build()
        workManager.enqueueUniquePeriodicWork(
            "notes-sync-periodic-$userId",
            ExistingPeriodicWorkPolicy.KEEP,
            trigger
        )
    }

    fun stopPeriodicSync(userId: String) {
        workManager.cancelUniqueWork("notes-sync-periodic-$userId")
    }
}
