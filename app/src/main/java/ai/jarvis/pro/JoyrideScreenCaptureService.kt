package ai.jarvis.pro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * User-approved MediaProjection capture. Supports either one snapshot or
 * foreground live sharing at a maximum of one JPEG frame per second.
 * Frames are broadcast in memory only and are never written to disk.
 */
class JoyrideScreenCaptureService : Service() {
    companion object {
        const val ACTION_RESULT = "ai.jarvis.pro.JOYRIDE_SCREEN_CAPTURE_RESULT"
        const val ACTION_STOP = "ai.jarvis.pro.JOYRIDE_SCREEN_CAPTURE_STOP"
        const val ACTION_STOPPED = "ai.jarvis.pro.JOYRIDE_SCREEN_CAPTURE_STOPPED"
        const val EXTRA_JPEG = "jpeg"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_CONTINUOUS = "continuous"
        private const val CHANNEL_ID = "joyride_screen_capture"
        private const val NOTIFICATION_ID = 4410
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private val finished = AtomicBoolean(false)
    @Volatile private var continuous = false
    @Volatile private var lastFrameAt = 0L
    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() { finish(null) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish(null)
            return START_NOT_STICKY
        }
        continuous = intent?.getBooleanExtra(EXTRA_CONTINUOUS, false) == true
        createNotificationChannel()
        val stopIntent = Intent(this, JoyrideScreenCaptureService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            NOTIFICATION_ID,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(if (continuous) "JARVIS live screen sharing" else "JARVIS screen analysis")
                .setContentText(if (continuous) "Screen frames are being shared with your active JARVIS Live session" else "Capturing one screen image after your approval")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .addAction(Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                    "Stop sharing",
                    stopPendingIntent
                ).build())
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("JARVIS screen capture")
                .setContentText("Capturing your approved screen")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .addAction(android.R.drawable.ic_media_pause, "Stop sharing", stopPendingIntent)
                .build()
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_RESULT_DATA) as? Intent
        if (resultData == null || resultCode == 0) {
            finish(null)
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels.coerceAtLeast(1)
            val height = metrics.heightPixels.coerceAtLeast(1)
            val density = metrics.densityDpi
            thread = HandlerThread("JoyrideScreenCapture").also { it.start() }
            val handler = Handler(thread!!.looper)
            projection?.registerCallback(projectionCallback, handler)
            reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 2)
            reader?.setOnImageAvailableListener({ source ->
                if (finished.get()) return@setOnImageAvailableListener
                val now = SystemClock.elapsedRealtime()
                if (continuous && now - lastFrameAt < 1000L) {
                    val stale = source.acquireLatestImage()
                    stale?.close()
                    return@setOnImageAvailableListener
                }
                val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val plane = image.planes[0]
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val paddedWidth = width + rowPadding / pixelStride
                    val padded = android.graphics.Bitmap.createBitmap(paddedWidth, height, android.graphics.Bitmap.Config.ARGB_8888)
                    padded.copyPixelsFromBuffer(plane.buffer)
                    val cropped = android.graphics.Bitmap.createBitmap(padded, 0, 0, width, height)
                    padded.recycle()
                    val maxSide = 1280
                    val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height).toFloat())
                    val bitmap = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(cropped, (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1), true).also { cropped.recycle() }
                    } else cropped
                    val output = ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, output)
                    bitmap.recycle()
                    val jpeg = output.toByteArray()
                    if (continuous) {
                        lastFrameAt = now
                        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_JPEG, jpeg))
                    } else {
                        finish(jpeg)
                    }
                } catch (_: Exception) {
                    if (!continuous) finish(null)
                } finally { image.close() }
            }, handler)
            display = projection?.createVirtualDisplay(
                "JARVIS-approved-screen",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface, null, handler
            )
            if (!continuous) handler.postDelayed({ finish(null) }, 7000)
        } catch (_: Exception) {
            finish(null)
        }
        return START_NOT_STICKY
    }

    private fun finish(jpeg: ByteArray?) {
        if (!finished.compareAndSet(false, true)) return
        if (!continuous) {
            sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).apply {
                if (jpeg != null) putExtra(EXTRA_JPEG, jpeg)
            })
        } else {
            sendBroadcast(Intent(ACTION_STOPPED).setPackage(packageName))
        }
        try { display?.release() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        try { thread?.quitSafely() } catch (_: Exception) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "JARVIS screen sharing", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (!finished.get()) finish(null)
        super.onDestroy()
    }
}
