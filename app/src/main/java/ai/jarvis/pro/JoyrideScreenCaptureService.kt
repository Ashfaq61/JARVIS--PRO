package ai.jarvis.pro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Captures exactly one user-authorized screen frame. No continuous recording,
 * storage, accessibility scraping, or microphone capture is performed.
 */
class JoyrideScreenCaptureService : Service() {
    companion object {
        const val ACTION_RESULT = "ai.jarvis.pro.JOYRIDE_SCREEN_CAPTURE_RESULT"
        const val EXTRA_JPEG = "jpeg"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "joyride_screen_capture"
        private const val NOTIFICATION_ID = 4410
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private val finished = AtomicBoolean(false)
    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() { finish(null) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("JARVIS screen analysis")
                .setContentText("Capturing one screen image after your approval")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("JARVIS screen analysis")
                .setContentText("Capturing one approved screen image")
                .setSmallIcon(android.R.drawable.ic_menu_view)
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
                val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val plane = image.planes[0]
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val paddedWidth = width + rowPadding / pixelStride
                    val padded = android.graphics.Bitmap.createBitmap(paddedWidth, height, android.graphics.Bitmap.Config.ARGB_8888)
                    padded.copyPixelsFromBuffer(plane.buffer)
                    val bitmap = android.graphics.Bitmap.createBitmap(padded, 0, 0, width, height)
                    padded.recycle()
                    val output = ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, output)
                    bitmap.recycle()
                    finish(output.toByteArray())
                } catch (_: Exception) {
                    finish(null)
                } finally { image.close() }
            }, handler)
            display = projection?.createVirtualDisplay(
                "JARVIS-one-shot-screen",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface, null, handler
            )
            handler.postDelayed({ finish(null) }, 7000)
        } catch (_: Exception) {
            finish(null)
        }
        return START_NOT_STICKY
    }

    private fun finish(jpeg: ByteArray?) {
        if (!finished.compareAndSet(false, true)) return
        if (jpeg != null) {
            sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_JPEG, jpeg))
        } else {
            sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName))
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
            val channel = NotificationChannel(CHANNEL_ID, "JARVIS screen capture", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (!finished.get()) finish(null)
        super.onDestroy()
    }
}
