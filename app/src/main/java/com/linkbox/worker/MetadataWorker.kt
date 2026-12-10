package com.linkbox.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.linkbox.LinkBoxApplication
import com.linkbox.network.MetadataResult
import java.util.concurrent.TimeUnit

/**
 * 元数据补全任务。
 * 前台已经尝试过一次，失败后交给 WorkManager 在网络可用时重试，保证收藏不会停在 PENDING。
 */
class MetadataWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val application = applicationContext as? LinkBoxApplication ?: return Result.success()
        val repository = application.container.linkRepository
        val singleId = inputData.getLong(KEY_LINK_ID, -1L)

        if (singleId > 0L) {
            return when (val result = repository.refreshMetadata(singleId)) {
                is MetadataResult.Success -> Result.success()
                is MetadataResult.Failure -> if (result.retryable && runAttemptCount < MAX_ATTEMPTS) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        }

        val pending = repository.getLinksNeedingMetadata(limit = 20)
        pending.forEach { link ->
            if (isStopped) return@forEach
            repository.refreshMetadata(link.id)
        }
        return Result.success()
    }

    companion object {
        private const val KEY_LINK_ID = "link_id"
        private const val KEY_SWEEP = "sweep"
        private const val MAX_ATTEMPTS = 3
        private const val UNIQUE_PREFIX = "linkbox-metadata-"

        fun enqueue(context: Context, linkId: Long) {
            val request = OneTimeWorkRequestBuilder<MetadataWorker>()
                .setInputData(workDataOf(KEY_LINK_ID to linkId))
                .setConstraints(networkConstraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("$UNIQUE_PREFIX$linkId", ExistingWorkPolicy.REPLACE, request)
        }

        fun enqueueSweep(context: Context) {
            val request = OneTimeWorkRequestBuilder<MetadataWorker>()
                .setInputData(workDataOf(KEY_SWEEP to true))
                .setConstraints(networkConstraints())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("${UNIQUE_PREFIX}sweep", ExistingWorkPolicy.KEEP, request)
        }

        private fun networkConstraints() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }
}
