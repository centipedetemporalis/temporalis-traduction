package com.andrick.traductor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.ByteArrayOutputStream

class CaptureService : Service() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_TRANSLATE = "translate"
        const val ACTION_STOP = "stop"
        const val CHANNEL = "traductor"
        const val NOTIF_ID = 1
        const val MAX_SIDE = 1800
    }

    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private lateinit var wm: WindowManager

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var imgThread: HandlerThread? = null
    private var latest: Image? = null
    private var closed = false

    private var overlay: View? = null
    private var overlayText: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Traductor", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent)
            ACTION_TRANSLATE -> translateTapped()
            ACTION_STOP -> shutdown()
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val tap = PendingIntent.getService(
            this, 0,
            Intent(this, CaptureService::class.java).setAction(ACTION_TRANSLATE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Traductor contextual")
            .setContentText("Toca aquí para traducir la pantalla")
            .setContentIntent(tap)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stop)
            .build()
    }

    private fun start(intent: Intent) {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        val code = intent.getIntExtra("code", 0)
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra("data", Intent::class.java)
        else
            intent.getParcelableExtra("data")
        if (data == null) {
            shutdown()
            return
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mpm.getMediaProjection(code, data)
        projection = proj
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                main.post { shutdown() }
            }
        }, main)

        val width: Int
        val height: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            width = b.width()
            height = b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            width = m.widthPixels
            height = m.heightPixels
        }
        val dpi = resources.displayMetrics.densityDpi

        val thread = HandlerThread("img").also { it.start() }
        imgThread = thread
        val r = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader = r
        r.setOnImageAvailableListener({ rd ->
            val img = try {
                rd.acquireLatestImage()
            } catch (e: Exception) {
                null
            }
            if (img != null) {
                synchronized(lock) {
                    latest?.close()
                    latest = img
                }
            }
        }, Handler(thread.looper))

        display = proj.createVirtualDisplay(
            "traductor", width, height, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            r.surface, null, null
        )
    }

    private fun translateTapped() {
        if (display == null) {
            shutdown()
            return
        }
        hideOverlay()
        // pequeña espera para que el panel de notificaciones se cierre antes de capturar
        main.postDelayed({ capture() }, 500)
    }

    private fun toBitmap(img: Image): Bitmap {
        val plane = img.planes[0]
        val buf = plane.buffer
        val ps = plane.pixelStride
        val rs = plane.rowStride
        val padding = rs - ps * img.width
        val full = Bitmap.createBitmap(img.width + padding / ps, img.height, Bitmap.Config.ARGB_8888)
        buf.rewind()
        full.copyPixelsFromBuffer(buf)
        return Bitmap.createBitmap(full, 0, 0, img.width, img.height)
    }

    private fun capture() {
        val bmp: Bitmap? = synchronized(lock) { latest?.let { toBitmap(it) } }
        if (bmp == null) {
            showOverlay("Todavía no hay captura. Mueve algo en pantalla y vuelve a intentarlo.")
            return
        }
        val longest = maxOf(bmp.width, bmp.height)
        val scaled = if (longest > MAX_SIDE) {
            val f = MAX_SIDE.toFloat() / longest
            Bitmap.createScaledBitmap(bmp, (bmp.width * f).toInt(), (bmp.height * f).toInt(), true)
        } else bmp
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        val jpeg = out.toByteArray()

        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val key = prefs.getString("key", "") ?: ""
        val model = prefs.getString("model", "gemini-3.8-flash, gemini-2.5-flash-lite") ?: "gemini-3.8-flash, gemini-2.5-flash-lite"
        val lang = prefs.getString("lang", "español") ?: "español"

        showOverlay("Traduciendo…")
        Thread {
            val result = try {
                Gemini.translate(key, model, lang, jpeg)
            } catch (e: Exception) {
                "Error de red: ${e.message}"
            }
            main.post { overlayText?.text = result }
        }.start()
    }

    private fun showOverlay(msg: String) {
        hideOverlay()
        val d = resources.displayMetrics.density
        val p = (12 * d).toInt()

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xF2202124.toInt())
            setPadding(p, p, p, p)
        }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bar.addView(
            TextView(this).apply {
                this.text = "Traducción"
                setTextColor(0xFF9AA0A6.toInt())
                textSize = 13f
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        bar.addView(TextView(this).apply {
            this.text = "\u2715"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(p * 2, 0, p, 0)
            setOnClickListener { hideOverlay() }
        })
        val tv = TextView(this).apply {
            this.text = msg
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(0, p, 0, 0)
        }
        val scroll = ScrollView(this).apply { addView(tv) }
        box.addView(bar)
        box.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.5).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM }

        try {
            wm.addView(box, lp)
            overlay = box
            overlayText = tv
        } catch (e: Exception) {
            // sin permiso de overlay
        }
    }

    private fun hideOverlay() {
        overlay?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        overlay = null
        overlayText = null
    }

    private fun shutdown() {
        if (closed) return
        closed = true
        hideOverlay()
        synchronized(lock) {
            latest?.close()
            latest = null
        }
        display?.release()
        reader?.close()
        projection?.stop()
        imgThread?.quitSafely()
        @Suppress("DEPRECATION")
        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }
}
