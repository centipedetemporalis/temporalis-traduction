package com.andrick.traductor

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val reqCapture = 1
    private val reqNotif = 2
    private var askedNotif = false

    private lateinit var keyField: EditText
    private lateinit var modelField: EditText
    private lateinit var langField: EditText
    private lateinit var status: TextView

    private fun field(hintText: String, value: String): EditText =
        EditText(this).apply {
            hint = hintText
            setText(value)
            setSingleLine(true)
        }

    private fun label(t: String): TextView =
        TextView(this).apply {
            text = t
            textSize = 14f
            setPadding(0, 28, 0, 4)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        col.addView(TextView(this).apply {
            text = "Traductor contextual"
            textSize = 22f
        })

        col.addView(label("API key de Gemini (gratis en aistudio.google.com)"))
        keyField = field("Pega tu API key", prefs.getString("key", "") ?: "")
        col.addView(keyField)

        col.addView(label("Modelos (en orden, separados por coma)"))
        modelField = field("Modelo", prefs.getString("model", "gemini-3.8-flash, gemini-2.5-flash-lite") ?: "gemini-3.8-flash, gemini-2.5-flash-lite")
        col.addView(modelField)

        col.addView(label("Traducir a (idioma)"))
        langField = field("Idioma", prefs.getString("lang", "español") ?: "español")
        col.addView(langField)

        val btn = Button(this).apply {
            text = "Guardar e iniciar"
            setOnClickListener {
                prefs.edit()
                    .putString("key", keyField.text.toString().trim())
                    .putString("model", modelField.text.toString().trim())
                    .putString("lang", langField.text.toString().trim())
                    .apply()
                begin()
            }
        }
        col.addView(btn)

        status = TextView(this).apply { setPadding(0, pad, 0, 0) }
        col.addView(status)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun begin() {
        if (keyField.text.toString().trim().isEmpty()) {
            status.text = "Falta la API key."
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            status.text = "Activa \"Mostrar sobre otras apps\" para esta app, vuelve y pulsa Iniciar otra vez."
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && !askedNotif &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askedNotif = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), reqNotif)
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), reqCapture)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == reqNotif) begin()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqCapture) {
            if (resultCode == RESULT_OK && data != null) {
                val i = Intent(this, CaptureService::class.java)
                    .setAction(CaptureService.ACTION_START)
                    .putExtra("code", resultCode)
                    .putExtra("data", data)
                startForegroundService(i)
                finish()
            } else {
                status.text = "Sin permiso de captura, no puedo funcionar."
            }
        }
    }
}
