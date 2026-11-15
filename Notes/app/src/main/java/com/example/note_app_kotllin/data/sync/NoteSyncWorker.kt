package com.example.note_app_kotllin.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.data.repostories.UserStyleRepository
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

class NoteSyncWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun styles(): UserStyleRepository
        fun notesRepository(): INotesRepository
        fun sessions(): SessionManager
        fun scheduler(): NoteSyncScheduler
    }

    override suspend fun doWork(): Result {
        val expectedUserId = inputData.getString(USER_ID) ?: return Result.failure()
        val dependencies = EntryPoints.get(applicationContext, Dependencies::class.java)
        val session = dependencies.sessions().load()
        if (session?.scope?.userId != expectedUserId) {
            if (inputData.getBoolean(PERIODIC, false)) {
                dependencies.scheduler().stopPeriodicSync(expectedUserId)
            }
            return Result.success()
        }
        if (inputData.getBoolean(PERIODIC, false)) {
            dependencies.scheduler().requestSync(expectedUserId)
            return Result.success()
        }
        val succeeded = if (inputData.getBoolean(STYLE_ONLY, false)) {
            dependencies.styles().sync(session.scope)
        } else {
            dependencies.scheduler().requestStyleSync(expectedUserId)
            dependencies.notesRepository().syncNotes(expectedUserId).isSuccess
        }
        return if (succeeded) {
            Result.success()
        } else if (dependencies.sessions().session.value?.scope !== session.scope) {
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val USER_ID = "user_id"
        const val STYLE_ONLY = "style_only"
        const val PERIODIC = "periodic"
    }
}
