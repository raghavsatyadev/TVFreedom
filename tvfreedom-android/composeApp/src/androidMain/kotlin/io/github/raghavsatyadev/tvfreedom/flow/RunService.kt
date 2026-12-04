package io.github.raghavsatyadev.tvfreedom.flow

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.github.raghavsatyadev.tvfreedom.ui.Progress

/**
 * Keeps TVFreedom running while a job talks to the TV and the user is in another app: without it the phone cuts the adb
 * connection (and may stop the app) mid-run. The work itself stays in the ViewModel; this only holds the process in
 * the foreground and shows the job's progress as an ongoing notification.
 */
class RunService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = build(this, last)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        else startForeground(ID, n)
        started = true
        // The job ended before the service got here: it has now kept Android's startForeground promise, so stop.
        if (!running) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        started = false
        super.onDestroy()
    }

    companion object {
        private const val ID = 1
        private const val CHANNEL = "run"
        private const val ASK_ID = 2
        private const val ASK_CHANNEL = "ask"
        private const val ASK_NAME = "Open TVFreedom to go on"
        private var last = Progress("TVFreedom", "Working")
        private var running = false
        /** True once onStartCommand has called startForeground; stopping before that crashes the app. */
        private var started = false

        /** Start (or update) the service; called from the foreground when a job begins. */
        fun start(ctx: Context, p: Progress) {
            last = p
            if (running) return update(ctx, p)
            running = runCatching { ctx.startForegroundService(Intent(ctx, RunService::class.java)) }.isSuccess
        }

        fun update(ctx: Context, p: Progress) {
            last = p
            if (running) manager(ctx).notify(ID, build(ctx, p))
            if (p.attention) manager(ctx).notify(ASK_ID, build(ctx, p, ASK_CHANNEL))
            else manager(ctx).cancel(ASK_ID)
        }

        fun stop(ctx: Context) {
            running = false
            manager(ctx).cancel(ASK_ID)
            // Not in the foreground yet: onStartCommand sees running == false and stops itself.
            if (started) ctx.stopService(Intent(ctx, RunService::class.java))
        }

        private fun manager(ctx: Context): NotificationManager {
            val m = ctx.getSystemService(NotificationManager::class.java)
            // Creating a channel again only renames it, so the new app name reaches the phone's settings.
            if (m.getNotificationChannel(ASK_CHANNEL)?.name != ASK_NAME) {
                m.createNotificationChannel(NotificationChannel(CHANNEL, "Work on the TV", NotificationManager.IMPORTANCE_LOW))
                m.createNotificationChannel(NotificationChannel(ASK_CHANNEL, ASK_NAME, NotificationManager.IMPORTANCE_HIGH))
            }
            return m
        }

        /** TVFreedom's status-bar icon; it lives in the app module (androidCMP), so it is found by name. */
        private fun icon(ctx: Context) = ctx.resources.getIdentifier("ic_notification", "drawable", ctx.packageName)
            .takeIf { it != 0 } ?: ctx.applicationInfo.icon

        private fun build(ctx: Context, p: Progress, channel: String = CHANNEL): Notification {
            manager(ctx)
            val open = PendingIntent.getActivity(ctx, 0, Intent().setClassName(ctx, "io.github.raghavsatyadev.tvfreedom.ui.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_IMMUTABLE)
            val b = Notification.Builder(ctx, channel)
                .setSmallIcon(icon(ctx))
                .setContentTitle(p.title)
                .setContentText(p.text)
                .setStyle(Notification.BigTextStyle().bigText(p.text))
                .setContentIntent(open)
                .setOnlyAlertOnce(channel == CHANNEL)
                .setOngoing(channel == CHANNEL)
                .setAutoCancel(channel != CHANNEL)
            if (channel == CHANNEL && p.total > 0) {
                if (Build.VERSION.SDK_INT >= 36) {
                    // One segment per step, filled as each one checks out (Android 16's live progress style).
                    try {
                        b.setStyle(Notification.ProgressStyle()
                            .setProgressSegments(List(p.total) { Notification.ProgressStyle.Segment(1) })
                            .setProgress(p.done))
                        try { b.setRequestPromotedOngoing(true) } catch (_: LinkageError) {}
                    } catch (_: LinkageError) {
                        b.setProgress(p.total, p.done, false)
                    }
                } else b.setProgress(p.total, p.done, false)
            } else if (channel == CHANNEL) b.setProgress(0, 0, true)
            return b.build()
        }
    }
}
