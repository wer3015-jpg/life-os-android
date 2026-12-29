package com.lifeos.app.data

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val outboxDao = LifeOsDatabase.get(applicationContext).outboxDao()
        val operations = outboxDao.getAll()

        operations.forEach { op ->
            Log.d(
                "LifeOS-Outbox",
                "#${op.id} ${op.operation} ${op.entityId} ${op.payload}"
            )
            outboxDao.deleteById(op.id)
        }

        return Result.success()
    }

    companion object {
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "outbox-sync",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}
