package com.sunshine.freeform.service

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import com.sunshine.freeform.R
import com.sunshine.freeform.room.NotificationAppsEntity

/**
 */
class NotificationService : NotificationListenerService() {

    companion object {
        var notificationApps: List<NotificationAppsEntity>? = null
        const val CHANNEL_ID = "CHANNEL_ID_SUNSHINE_FREEFORM_NOTIFICATION"

        var onlyEnableLandscape = false
    }

    private var notificationManager: NotificationManager? = null
    private var sp: SharedPreferences? = null
    private var orientation = Configuration.ORIENTATION_UNDEFINED

    /**
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        sp = application.getSharedPreferences("com.sunshine.freeform_preferences", Context.MODE_PRIVATE)
        orientation = resources.configuration.orientation
        onlyEnableLandscape = sp?.getBoolean("switch_preference_only_enable_landscape", false)!!
    }

    private var lastNotificationTime = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (!sp?.getBoolean("switch_notify", false)!!) return
        if (sbn?.packageName == "com.sunshine.freeform") return
        if (onlyEnableLandscape && orientation != Configuration.ORIENTATION_LANDSCAPE) return
        if (!notificationApps.isNullOrEmpty() && sbn != null && notificationManager != null) {

            notificationApps?.forEach {
                if (it.packageName == sbn.packageName) {

                    if (!sbn.isClearable) return

                    if (sbn.postTime == lastNotificationTime) return

                    bubbleNotification(sbn)

                    cancelNotification(sbn.key)
                    lastNotificationTime = sbn.postTime
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        orientation = resources.configuration.orientation
    }

    /**
     */
    @SuppressLint("UseCompatLoadingForDrawables", "UnspecifiedImmutableFlag")
    private fun bubbleNotification(sbn: StatusBarNotification) {
        val extras = sbn.notification?.extras
        val title = extras?.getString(Notification.EXTRA_TITLE)
        val text = extras?.getString(Notification.EXTRA_TEXT)
        val smallIcon: Icon = sbn.notification.smallIcon
        val largeIcon: Icon? = try {
            sbn.notification.getLargeIcon()
        }catch (e: Exception) {
            null
        }

        val channel = NotificationChannel(
            CHANNEL_ID,
                getString(R.string.freeform_channel_id),
                NotificationManager.IMPORTANCE_HIGH
        )
        notificationManager!!.createNotificationChannel(channel)

        val intent = Intent(this, NotificationIntentService::class.java)
        intent.putExtra("package", sbn.packageName)
        val pendingIntent = PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val freeFormButton = Notification.Action.Builder(smallIcon, getString(R.string.open_by_freeform), pendingIntent).build()


        val notificationBuilder = Notification.Builder(this,
            CHANNEL_ID
        )
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(System.currentTimeMillis())
            .setSmallIcon(smallIcon)
            .setAutoCancel(true)
            .setContentIntent(sbn.notification.contentIntent)
            .addAction(freeFormButton)
            .setCustomHeadsUpContentView(setFullScreenRemoteViews("$title $text", pendingIntent))
        if (largeIcon != null) notificationBuilder.setLargeIcon(largeIcon)
        val notification = notificationBuilder.build()

        notification.flags = Notification.FLAG_AUTO_CANCEL
        notificationManager!!.notify(2, notification)
    }

    private fun setFullScreenRemoteViews(notificationText: String, pendingIntent: PendingIntent): RemoteViews {
        val remoteViews = RemoteViews(packageName, R.layout.view_notification)
        remoteViews.setTextViewText(R.id.textView_notificatin, notificationText)
        remoteViews.setOnClickPendingIntent(R.id.button_notification, pendingIntent)

        return remoteViews
    }

}