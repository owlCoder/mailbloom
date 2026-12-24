package com.stative.mailbloom.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** What is due: a scheduled message to send, or a reminder to bring back. */
enum class LaterKind { SEND, REMIND }

/**
 * Arms one alarm per waiting message. The alarm only starts a [LaterWorker], which waits for a
 * connection if it needs one and survives the process. Alarms are lost on reboot, so they are
 * armed again from the database then and at every start (see `LaterActions.rearm`); a time
 * that has already passed fires at once.
 */
@Singleton
class LaterScheduler @Inject constructor(@ApplicationContext private val context: Context) {

    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun arm(kind: LaterKind, messageId: String, atMillis: Long) {
        val manager = alarms ?: return
        val intent = pendingIntent(kind, messageId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent)
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent)
        }
    }

    fun disarm(kind: LaterKind, messageId: String) {
        alarms?.cancel(pendingIntent(kind, messageId))
        WorkManager.getInstance(context).cancelUniqueWork(workName(kind, messageId))
    }

    private fun pendingIntent(kind: LaterKind, messageId: String): PendingIntent {
        val intent = Intent(context, LaterAlarmReceiver::class.java)
            // The data Uri is what tells one message's alarm from another's.
            .setData(Uri.fromParts("mailbloom-later", "${kind.name}/$messageId", null))
            .putExtra(LaterWorker.KEY_KIND, kind.name)
            .putExtra(LaterWorker.KEY_MESSAGE_ID, messageId)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

internal fun workName(kind: LaterKind, messageId: String) = "later_${kind.name}_$messageId"

class LaterAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = LaterKind.entries.firstOrNull { it.name == intent.getStringExtra(LaterWorker.KEY_KIND) } ?: return
        val messageId = intent.getStringExtra(LaterWorker.KEY_MESSAGE_ID) ?: return
        val constraints = Constraints.Builder()
        if (kind == LaterKind.SEND) constraints.setRequiredNetworkType(NetworkType.CONNECTED)
        val request = OneTimeWorkRequestBuilder<LaterWorker>()
            .setConstraints(constraints.build())
            .setInputData(workDataOf(LaterWorker.KEY_KIND to kind.name, LaterWorker.KEY_MESSAGE_ID to messageId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        // KEEP: a run that is already under way must not be cut off halfway through sending.
        WorkManager.getInstance(context).enqueueUniqueWork(workName(kind, messageId), ExistingWorkPolicy.KEEP, request)
    }
}
