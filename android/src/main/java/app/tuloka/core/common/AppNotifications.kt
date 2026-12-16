package app.tuloka.core.common

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.tuloka.R
import app.tuloka.presentation.MainActivity
import app.tuloka.core.update.UpdateSkipReceiver

class AppNotifications(
    private val context: Context
) {

    @SuppressLint("MissingPermission")
    fun notifyFailure(title: String, message: String) {
        if (!hasPermission()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_FAILURES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(screenIntent(DESTINATION_TRANSFERS, REQUEST_FAILURE))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_FAILURE, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyBackupResult(title: String, message: String) {
        if (!hasPermission()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(screenIntent(DESTINATION_TRANSFERS, REQUEST_BACKUP))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BACKUP, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyBackupStopped(age: String) {
        if (!hasPermission()) return
        val message = context.getString(R.string.notification_backup_stopped_message, age)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_backup_stopped_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(screenIntent(DESTINATION_BACKUP, REQUEST_BACKUP_STOPPED))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID_BACKUP_STOPPED, notification)
        }
    }

    fun cancelBackupStopped() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_BACKUP_STOPPED)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyWeeklyDigest(files: Int, size: String) {
        if (!hasPermission()) return
        val message = context.getString(R.string.notification_digest_message, files, size)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_digest_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(screenIntent(DESTINATION_BACKUP, REQUEST_DIGEST))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DIGEST, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyDropArrivals(count: Int) {
        if (!hasPermission()) return
        val title = context.getString(R.string.notification_drop_title)
        val message = context.resources.getQuantityString(
            R.plurals.notification_drop_message,
            count,
            count
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DROP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(screenIntent(DESTINATION_DROP, REQUEST_DROP))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID_DROP, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyUpdate(title: String, message: String, version: String) {
        if (!hasPermission()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(screenIntent(DESTINATION_UPDATE, REQUEST_UPDATE))
            .addAction(
                0,
                context.getString(R.string.notification_update_skip),
                skipIntent(version)
            )
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, notification)
        }
    }

    private fun skipIntent(version: String): PendingIntent {
        val intent = Intent(context, UpdateSkipReceiver::class.java)
            .putExtra(EXTRA_VERSION, version)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_SKIP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun screenIntent(destination: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_DESTINATION
            putExtra(EXTRA_DESTINATION, destination)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED

    fun createChannels() {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TRANSFERS,
                context.getString(R.string.notification_channel_transfers),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_transfers_desc)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BACKUP,
                context.getString(R.string.notification_channel_backup),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = context.getString(R.string.notification_channel_backup_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.notification_channel_updates),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = context.getString(R.string.notification_channel_updates_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STREAMING,
                context.getString(R.string.notification_channel_streaming),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_streaming_desc)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_reminders_desc)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FAILURES,
                context.getString(R.string.notification_channel_failures),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.notification_channel_failures_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DROP,
                context.getString(R.string.notification_channel_drop),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.notification_channel_drop_desc) }
        )
    }

    companion object {
        const val ACTION_OPEN_DESTINATION = "app.tuloka.OPEN"
        const val EXTRA_DESTINATION = "destination"
        const val EXTRA_VERSION = "version"
        const val DESTINATION_TRANSFERS = NotificationDestinations.TRANSFERS
        const val DESTINATION_FILES = NotificationDestinations.FILES
        const val DESTINATION_NOTE = NotificationDestinations.NOTE
        const val DESTINATION_UPDATE = NotificationDestinations.UPDATE
        const val DESTINATION_BACKUP = NotificationDestinations.BACKUP
        const val DESTINATION_DROP = NotificationDestinations.DROP
        private const val REQUEST_FAILURE = 1
        private const val REQUEST_BACKUP = 2
        private const val REQUEST_QUEUE = 3
        private const val REQUEST_UPDATE = 4
        private const val REQUEST_SKIP = 5
        private const val REQUEST_BACKUP_STOPPED = 6
        private const val REQUEST_DIGEST = 7
        private const val REQUEST_DROP = 8
        const val CHANNEL_TRANSFERS = "transfers"
        const val CHANNEL_BACKUP = "backup"
        const val CHANNEL_FAILURES = "failures"
        const val CHANNEL_UPDATES = "updates"
        const val CHANNEL_STREAMING = "streaming"
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_DROP = "drop"
        const val NOTIFICATION_ID_TRANSFER_QUEUE = 1001
        const val NOTIFICATION_ID_BACKUP = 1002
        const val NOTIFICATION_ID_FAILURE = 1003
        const val NOTIFICATION_ID_UPDATE = 1004
        const val NOTIFICATION_ID_PUBLISH = 1005
        const val NOTIFICATION_ID_STREAM = 1006
        const val NOTIFICATION_ID_FREE_UP_SPACE = 1007
        const val NOTIFICATION_ID_BACKUP_STOPPED = 1008
        const val NOTIFICATION_ID_DIGEST = 1009
        const val NOTIFICATION_ID_DROP = 1010
    }
}
