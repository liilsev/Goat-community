package com.example.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Runs uploads outside any screen. A foreground service with a progress notification keeps
 * the app alive while a large file goes up.
 */
object Uploads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: Context
    internal var active = 0
        private set
    internal var service: UploadService? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    /** [work] reports progress from 0 to 100 and returns the message to show when it ends. */
    fun start(work: suspend (progress: (Int) -> Unit) -> String) {
        active++
        show("Starting upload…")
        runCatching { ContextCompat.startForegroundService(app, Intent(app, UploadService::class.java)) }
        scope.launch {
            var shown = -1
            val message = try {
                work { percent ->
                    if (percent != shown) {
                        shown = percent
                        scope.launch { if (active > 0) update(percent) }
                    }
                }
            } catch (e: Exception) {
                "Upload failed: ${e.message}"
            }
            active--
            if (active == 0) {
                service?.stopSelf()
                NotificationManagerCompat.from(app).cancel(NOTIFICATION)
            }
            if (message.isNotBlank()) Toast.makeText(app, message, Toast.LENGTH_LONG).show()
        }
    }

    internal const val NOTIFICATION = 4102
    private const val CHANNEL = "uploads"

    internal fun notification(context: Context, text: String, percent: Int = -1) = run {
        if (Build.VERSION.SDK_INT >= 26) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, "Uploads", NotificationManager.IMPORTANCE_LOW),
            )
        }
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle("Goat Community")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .build()
    }

    private fun update(percent: Int) = show("Uploading… $percent%", percent)

    private fun show(text: String, percent: Int = -1) {
        runCatching { NotificationManagerCompat.from(app).notify(NOTIFICATION, notification(app, text, percent)) }
    }
}

class UploadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Uploads.service = this
        ServiceCompat.startForeground(
            this,
            Uploads.NOTIFICATION,
            Uploads.notification(this, "Uploading…"),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        // The upload may already be over by the time the system starts this.
        if (Uploads.active == 0) stopSelf()
        return START_NOT_STICKY
    }

    // Android 15 ends this kind of service after six hours a day; not stopping then is a crash.
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() {
        Uploads.service = null
    }
}
