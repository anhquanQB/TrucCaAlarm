package com.trucca.alarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trucca.alarm.R

object WatchNotifier {

    const val WATCH_CHANNEL_ID = "trucca_huawei_watch_msg_v4"

    fun loadAppAvatarBitmap(context: Context): Bitmap? {
        return try {
            val size = 256
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)
            val fgDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
                ?: ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?: context.packageManager.getApplicationIcon(context.packageName)

            bgDrawable?.let {
                it.setBounds(0, 0, size, size)
                it.draw(canvas)
            }
            fgDrawable.setBounds(0, 0, size, size)
            fgDrawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            WATCH_CHANNEL_ID,
            "Thông báo đồng hồ Huawei Watch",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Kênh đồng bộ thông báo và rung nhịp 1,0 giây sang Huawei Watch GT 6 Pro"
            setSound(soundUri, audioAttrs)
            enableVibration(true)
            enableLights(true)
            vibrationPattern = longArrayOf(0, 800, 200, 800)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun sendWatchAlert(
        context: Context,
        title: String,
        body: String,
        notificationId: Int,
        stopPendingIntent: PendingIntent? = null,
        isCallAlert: Boolean = false
    ) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notificationId)

        val openPopupPi = PendingIntent.getActivity(
            context,
            notificationId + 3000,
            Intent(context, WakePopupActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
                putExtra(AlarmService.EXTRA_TITLE, title)
                putExtra(AlarmService.EXTRA_DETAIL, body)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelAlarmPi = stopPendingIntent ?: PendingIntent.getService(
            context,
            notificationId + 5000,
            Intent(context, AlarmService::class.java).apply {
                action = AlarmService.ACTION_CANCEL_1H
                putExtra(AlarmService.EXTRA_NOTIF_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, WATCH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(loadAppAvatarBitmap(context))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPopupPi)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isCallAlert) NotificationCompat.CATEGORY_CALL else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setWhen(System.currentTimeMillis())
            .setAutoCancel(false)
            .setOngoing(false)
            .setOnlyAlertOnce(false)
            .addAction(0, "HỦY BÁO THỨC", cancelAlarmPi)

        nm.notify(notificationId, builder.build())
    }

    fun sendTestWatchNotification(context: Context, selectedKip: String, members: String) {
        val notifId = 8802
        val cancelPi = PendingIntent.getService(
            context,
            9901,
            Intent(context, AlarmService::class.java).apply {
                action = AlarmService.ACTION_CANCEL_1H
                putExtra(AlarmService.EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        sendWatchAlert(
            context = context,
            title = "Thử chuông • Kíp $selectedKip",
            body = if (members.isNotBlank()) "THỬ CHUÔNG • $members" else "THỬ CHUÔNG • Kiểm tra rung điện thoại & đồng hồ",
            notificationId = notifId,
            stopPendingIntent = cancelPi,
            isCallAlert = false
        )
    }
}
