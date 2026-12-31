package com.stative.mailbloom.sync

import java.time.LocalTime
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.LocusIdCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import com.stative.mailbloom.MainActivity
import com.stative.mailbloom.R
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.i18n.stringsFor
import com.stative.mailbloom.data.local.entity.MessageEntity

/**
 * Posts a "new mail" notification for freshly-synced inbox messages. Called from
 * [SyncRepository] after a sync pass upserts new messages into an INBOX-type folder —
 * Sent/Drafts/Trash syncs never reach here, only genuinely new incoming mail does.
 *
 * The channel is `IMPORTANCE_DEFAULT`, so it notifies the user the way a mail app should.
 *
 * When more than one message arrives in a single sync pass, each message gets its own child
 * notification (unique id derived from [MessageEntity.id], same [GROUP_KEY]) in addition to a
 * `setGroupSummary` notification — standard Android notification grouping. This is what lets
 * the user expand the "N new messages" stack and tap an individual line to open that exact
 * message, rather than every line opening whichever message happened to be first.
 */
@Singleton
class NewMailNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsStore: PrefsStore,
) {

    suspend fun notifyNewMessages(accountDisplayName: String, messages: List<MessageEntity>) {
        if (messages.isEmpty()) return
        if (!prefsStore.notificationsEnabledPref.first()) return
        if (messages.first().accountId in prefsStore.mutedAccounts.first()) return
        val now = LocalTime.now()
        val quiet = prefsStore.quietHours.first().covers(now.hour * 60 + now.minute)
        val soundEnabled = !quiet && prefsStore.notificationSoundEnabledPref.first()
        // Resolved from the stored preference, not CurrentStrings: this runs from background
        // sync where no UI has composed yet to keep that snapshot in step with the language.
        val strings = stringsFor(prefsStore.languagePref.first())
        val channelId = if (quiet) ensureQuietChannel() else ensureChannel(soundEnabled)
        val manager = context.getSystemService(NotificationManager::class.java)

        if (messages.size == 1) {
            val message = messages.first()
            manager.notify(
                notificationIdFor(message.id),
                buildSingleMessageNotification(channelId, soundEnabled, accountDisplayName, message, strings, isGrouped = false),
            )
            unlistShortcuts(messages)
            return
        }

        // Grouped notifications: one real notification per message (so each is individually
        // tappable/dismissable and opens its own message) plus a group-summary notification —
        // the summary is what collapses/expands the stack ("N new messages"), same as Gmail's
        // Android app. All share [GROUP_KEY] so the system associates them.
        // Only the newest get their own: the system caps an app's notifications, and a long
        // backlog would otherwise bury the shade.
        messages.takeLast(MAX_CHILD_NOTIFICATIONS).forEach { message ->
            manager.notify(
                notificationIdFor(message.id),
                buildSingleMessageNotification(channelId, soundEnabled, accountDisplayName, message, strings, isGrouped = true),
            )
        }
        manager.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification(channelId, soundEnabled, accountDisplayName, messages, strings))
        unlistShortcuts(messages)
    }

    /** The reminder the user asked for, so it is shown whatever the new-mail switch says. */
    suspend fun notifyReminder(accountDisplayName: String, message: MessageEntity) {
        val strings = stringsFor(prefsStore.languagePref.first())
        post(message, strings.reminderTitle(message.fromName.ifBlank { message.fromAddress }), accountDisplayName, strings)
    }

    /** Takes down the notifications of mail that has been opened, read or removed. The group
     * goes with its last message: the system would otherwise leave the empty stack behind. */
    fun dismiss(messageIds: Collection<String>) {
        if (messageIds.isEmpty()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val ids = messageIds.mapTo(HashSet()) { notificationIdFor(it) }
        // Read before cancelling, which the system carries out on its own time.
        val shown = manager.activeNotifications
        ids.forEach(manager::cancel)
        val grouped = shown.filter { it.notification.group == GROUP_KEY && it.id != SUMMARY_NOTIFICATION_ID }
        if (grouped.any { it.id in ids } && grouped.all { it.id in ids }) manager.cancel(SUMMARY_NOTIFICATION_ID)
    }

    /** A scheduled message that could not be sent; tapping opens the list it is waiting in. */
    suspend fun notifySendFailed(draft: MessageEntity) {
        val strings = stringsFor(prefsStore.languagePref.first())
        post(draft, strings.scheduledFailed, draft.toAddresses, strings)
    }

    private suspend fun post(message: MessageEntity, title: String, subText: String, strings: Strings) {
        val sound = prefsStore.notificationSoundEnabledPref.first()
        val builder = NotificationCompat.Builder(context, ensureChannel(sound))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message.subject.ifBlank { strings.detailNoSubject })
            .setSubText(subText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(message.id))
            .applyPreOSound(sound)
        context.getSystemService(NotificationManager::class.java)
            .notify(notificationIdFor(message.id), builder.build())
    }

    private fun buildSingleMessageNotification(
        channelId: String,
        soundEnabled: Boolean,
        accountDisplayName: String,
        message: MessageEntity,
        strings: Strings,
        isGrouped: Boolean,
    ): Notification {
        val senderLabel = message.fromName.ifBlank { message.fromAddress }
        val sender = personFor(message, senderLabel)
        val subject = message.subject.ifBlank { strings.detailNoSubject }
        val text = if (message.snippet.isBlank()) subject else "$subject\n${message.snippet}"
        val shortcutId = publishShortcut(message, sender, senderLabel)
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(senderLabel)
            .setContentText(subject)
            .setStyle(
                NotificationCompat.MessagingStyle(Person.Builder().setName(accountDisplayName.ifBlank { "Mailbloom" }).build())
                    .addMessage(text, message.sentAt, sender),
            )
            .setShortcutId(shortcutId)
            .setLocusId(LocusIdCompat(shortcutId))
            .setCategory(NotificationCompat.CATEGORY_EMAIL)
            .setSubText(accountDisplayName)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(message.id))
            .apply { if (isGrouped) setGroup(GROUP_KEY) }
            .applyPreOSound(soundEnabled)
            .build()
    }

    private fun personFor(message: MessageEntity, label: String): Person =
        Person.Builder()
            .setName(label)
            .setKey(message.fromAddress.lowercase())
            .setIcon(senderIcon(label))
            .build()

    /** Android puts a person's picture where the app icon was only for a notification tied to
     * a long-lived shortcut. Returns the shortcut's id. */
    private fun publishShortcut(message: MessageEntity, sender: Person, label: String): String {
        val id = shortcutId(message)
        val shortcut = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label.ifBlank { "Mailbloom" })
            .setIcon(sender.icon)
            .setPerson(sender)
            .setLongLived(true)
            .setLocusId(LocusIdCompat(id))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        // Without it the notification still arrives, only with the plain layout.
        runCatching { ShortcutManagerCompat.pushDynamicShortcut(context, shortcut) }
        return id
    }

    private fun shortcutId(message: MessageEntity) = "sender:${message.fromAddress.lowercase()}"

    /** Takes the senders back out of the app icon's menu once their notifications are up. The
     * system keeps a long-lived shortcut for as long as a notification uses it. */
    private fun unlistShortcuts(messages: List<MessageEntity>) {
        runCatching { ShortcutManagerCompat.removeDynamicShortcuts(context, messages.map(::shortcutId)) }
    }

    private fun buildSummaryNotification(
        channelId: String,
        soundEnabled: Boolean,
        accountDisplayName: String,
        messages: List<MessageEntity>,
        strings: Strings,
    ): Notification {
        val inboxStyle = NotificationCompat.InboxStyle()
            .setSummaryText(accountDisplayName)
        messages.takeLast(MAX_INBOX_STYLE_LINES).reversed().forEach { message ->
            val senderLabel = message.fromName.ifBlank { message.fromAddress }
            inboxStyle.addLine("$senderLabel: ${message.subject.ifBlank { strings.detailNoSubject }}")
        }

        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.notificationNewMessages(messages.size))
            .setContentText(accountDisplayName)
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(messages.last().id))
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .applyPreOSound(soundEnabled)
            .build()
    }

    /** Stable per-message notification id (so re-notifying the same message, e.g. a second
     * sync pass that somehow re-delivers it, updates rather than duplicates it) while staying
     * distinct from [SUMMARY_NOTIFICATION_ID]. */
    private fun notificationIdFor(messageId: String): Int {
        val hash = messageId.hashCode() and 0x7FFFFFFF
        return if (hash == SUMMARY_NOTIFICATION_ID) hash + 1 else hash
    }

    /** Below API 26 there is no notification channel to carry the sound, so it must be set
     * directly on the notification — a no-op on API 26+, where [ensureChannel] already picked
     * the channel with (or without) sound baked in. */
    private fun NotificationCompat.Builder.applyPreOSound(soundEnabled: Boolean): NotificationCompat.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return this
        return if (soundEnabled) {
            setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)
        } else {
            setSound(null)
        }
    }

    private fun contentIntent(messageId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MESSAGE_ID, messageId)
        }
        return PendingIntent.getActivity(
            context,
            messageId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** No sound and no vibration; the mail still shows up in the shade. */
    private fun ensureQuietChannel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_QUIET,
                    context.getString(R.string.new_mail_quiet_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        return CHANNEL_ID_QUIET
    }

    /** Returns the channel id to post on for the current sound preference. Two separate
     * channels (rather than one channel with a mutable sound) because
     * [NotificationChannel.setSound] only has effect at creation time on API 26+ — once a
     * channel exists, the user's own system Settings entry for it wins forever, so flipping
     * the in-app sound toggle on an already-created channel would silently do nothing. */
    private fun ensureChannel(soundEnabled: Boolean): String {
        val channelId = if (soundEnabled) CHANNEL_ID_SOUND else CHANNEL_ID_SILENT
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return channelId
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            channelId,
            context.getString(R.string.new_mail_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        if (soundEnabled) {
            channel.setSound(
                android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        } else {
            channel.setSound(null, null)
        }
        manager.createNotificationChannel(channel)
        return channelId
    }

    companion object {
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        private const val CHANNEL_ID_SILENT = "new_mail"
        private const val CHANNEL_ID_SOUND = "new_mail_sound"
        private const val CHANNEL_ID_QUIET = "new_mail_quiet"
        private const val GROUP_KEY = "com.stative.mailbloom.NEW_MAIL_GROUP"
        private const val SUMMARY_NOTIFICATION_ID = 2001
        private const val MAX_INBOX_STYLE_LINES = 5
        private const val MAX_CHILD_NOTIFICATIONS = 10
    }
}
