package com.stative.mailbloom.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.stative.mailbloom.data.repository.LaterActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Does what became due: sends a scheduled message or brings a reminder back. */
@HiltWorker
class LaterWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val later: LaterActions,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val messageId = inputData.getString(KEY_MESSAGE_ID) ?: return Result.failure()
        return when (inputData.getString(KEY_KIND)) {
            LaterKind.REMIND.name -> {
                later.remind(messageId)
                Result.success()
            }
            LaterKind.SEND.name ->
                if (later.sendDue(messageId, lastAttempt = runAttemptCount >= MAX_ATTEMPTS)) Result.success()
                else Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KEY_MESSAGE_ID = "message_id"
        /** With the doubling backoff this is about an hour of trying. */
        private const val MAX_ATTEMPTS = 6
    }
}
