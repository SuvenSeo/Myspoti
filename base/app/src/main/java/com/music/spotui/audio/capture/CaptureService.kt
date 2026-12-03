package com.music.spotui.audio.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.myspoti.engine.R

/**
 * Holds Show mode's capture while it runs. Android 14+ only lets an app call
 * [MediaProjectionManager.getMediaProjection] from a foreground service of type
 * `mediaProjection`, and the notification tells the user the app is listening to its own sound;
 * that is why the capture is a service and not a thread in the screen.
 *
 * The projection token comes from the consent dialog the self-test screen (or the Show mode toggle)
 * got from the system, as the result Intent of its activity. Nothing is kept across process death:
 * the token cannot be reused, so a restarted process simply has no capture, and the service is
 * START_NOT_STICKY.
 */
class CaptureService : Service() {
    private var session: CaptureSession? = null

    companion object {
        const val ID = 7412
        private const val CHANNEL = "show_mode"
        private const val ACTION_START = "com.music.spotui.audio.capture.START"
        private const val ACTION_STOP = "com.music.spotui.audio.capture.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"
        private const val EXTRA_LOW_RATE = "low_rate"

        /** Starts the capture from the projection consent result. Must be called while the app is in front. */
        fun start(context: Context, resultCode: Int, data: Intent, lowRate: Boolean) {
            val intent = Intent(context, CaptureService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
                .putExtra(EXTRA_LOW_RATE, lowRate)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, CaptureService::class.java).setAction(ACTION_STOP)) }
        }

        /** The notification the service starts with, built before the service is up. */
        internal fun notification(context: Context): Notification {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL) == null) manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.capture_notice_channel), NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) },
            )
            val open = PendingIntent.getActivity(
                context, 0, Intent(Intent.ACTION_MAIN).setClassName(context, "app.myspoti.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.msp_ic_notification)
                .setContentTitle(context.getString(R.string.capture_notice_title))
                .setContentText(context.getString(R.string.capture_notice_text))
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(open)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                session?.close()
                session = null
                CaptureState.idle()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                // Foreground first: getMediaProjection below is refused otherwise on Android 14+.
                runCatching {
                    startForeground(ID, notification(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
                }
                begin(intent)
            }
        }
        return START_NOT_STICKY
    }

    private fun begin(intent: Intent) {
        val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val data = intent.getParcelableExtra(EXTRA_RESULT_DATA) as? Intent
        val lowRate = intent.getBooleanExtra(EXTRA_LOW_RATE, false)
        if (code == 0 || data == null) {
            fail("Refused: no projection consent result reached the capture service.")
            return
        }
        val projection = try {
            getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
        } catch (e: Throwable) {
            fail("Refused: the system would not issue a projection (${e.message}).")
            return
        } ?: run {
            fail("Refused: the system issued no projection token.")
            return
        }
        CaptureState.starting()
        val run = CaptureSession(this, projection, lowRate)
        session = run
        if (!run.start()) {
            val why = run.startFailure ?: "the recorder did not start"
            run.close()
            session = null
            fail("No audio: $why.")
            return
        }
        CaptureState.running(run)
    }

    private fun fail(reason: String) {
        val refused = reason.startsWith("Refused")
        CaptureState.ended(CaptureVerdict(if (refused) CaptureStatus.REFUSED else CaptureStatus.NO_AUDIO, reason))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        session?.close()
        session = null
        if (CaptureState.session != null) CaptureState.idle()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The app was swiped away: nothing left to capture, and the projection must not outlive it.
        session?.close()
        session = null
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}
