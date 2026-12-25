package com.example.leoncestb

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.Worker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * Renewal reminders. A background job runs about once a day. When access ends
 * within 5 days, it posts a notification with the end date, the days left, and
 * the device ID the admin needs for renewal.
 */
object LicenseReminder {

    private const val CHANNEL_ID = "license_reminders"
    private const val NOTIFICATION_ID = 4201
    private const val WORK_NAME = "license_daily_reminder"
    private const val REMINDER_WINDOW_SEC = 5 * 86_400L
    private const val PREFS = "leonce_license"
    private const val KEY_NOTIF_ASKED = "notif_asked"

    /** Starts the daily job once. Safe to call repeatedly. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<LicenseReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /** Called by the worker. Posts a reminder only inside the 5-day window. */
    fun check(context: Context) {
        val expiry = LicenseManager.expiryAt(context) ?: return
        val remaining = expiry - LicenseManager.trustedNowSec(context)
        if (remaining <= 0 || remaining > REMINDER_WINDOW_SEC) return

        val days = ceil(remaining / 86_400.0).toInt()
        val endDate = SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault())
            .format(Date(expiry * 1000))
        val dayWord = if (days == 1) "day" else "days"
        post(
            context,
            "LeonceSTB+ access ends in $days $dayWord",
            "Access ends $endDate. To renew, send this device ID to the admin with payment: " +
                LicenseManager.deviceId(context)
        )
    }

    /** True when the app should ask for notification permission (Android 13+), once. */
    fun shouldAskPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        val asked = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIF_ASKED, false)
        return !granted && !asked
    }

    fun markPermissionAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, title: String, text: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val channel = NotificationChannelCompat.Builder(
            CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT
        ).setName("Subscription reminders").build()
        manager.createNotificationChannel(channel)

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        // Same ID every day, so the reminder updates instead of piling up.
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}

/** Runs once a day from WorkManager, even when the app is closed. */
class LicenseReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        LicenseReminder.check(applicationContext)
        return Result.success()
    }
}
