package com.andrick.traductor

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {

    private val reqCapture = 1
    private val reqNotif = 2
    private var askedNotif = false

    private lateinit var prefs: SharedPreferences
    private lateinit var keyField: EditText
    private lateinit var modelField: EditText
    private lateinit var langSpinner: Spinner
    private lateinit var modeSpinner: Spinner
    private lateinit var promptField: EditText
    private lateinit var promptLabel: TextView
    private lateinit var modeDesc: TextView
    private lateinit var ignoreBtn: Button
    private lateinit var status: TextView

    private val langList = Langs.all
    private var ignored = mutableSetOf<String>()
    private var curMode = Modes.NORMAL
    private var extraText = ""
    private var customText = ""

    private fun t(k: String) = Strings.t(this, k)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun field(hintText: String, value: String): EditText =
        EditText(this).apply {
            hint = hintText
            setText(value)
            setSingleLine(true)
        }

    private fun label(text: String): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 14f
            setPadding(0, dp(14), 0, dp(2))
        }

    private fun adapter(items: List<String>): ArrayAdapter<String> =
        ArrayAdapter(this, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun onPick(block: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
            block(pos)
        }

        override fun onNothingSelected(p: AdapterView<*>?) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        if (prefs.getString("ui", null) == null) {
            val sys = Strings.systemSupported()
            if (sys != null) {
                prefs.edit().putString("ui", sys).apply()
                buildScreen()
            } else {
                showUiPicker()
            }
        } else {
            buildScreen()
        }
    }

    /** Primera vez y el idioma del sistema no está entre los de la app: se elige antes que nada. */
    private fun showUiPicker() {
        val pad = dp(24)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
        }
        col.addView(TextView(this).apply {
            text = "Choose your language\nElige tu idioma\nВыберите язык"
            textSize = 20f
            setPadding(0, 0, 0, pad)
        })
        for ((code, name) in Strings.supported) {
            col.addView(Button(this).apply {
                text = name
                setOnClickListener {
                    prefs.edit().putString("ui", code).apply()
                    buildScreen()
                }
            })
        }
        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun buildScreen() {
        val pad = dp(16)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        col.addView(TextView(this).apply {
            text = t("app_title")
            textSize = 22f
        })

        // API key y modelos
        col.addView(label(t("api_label")))
        keyField = field(t("api_hint"), prefs.getString("key", "") ?: "")
        col.addView(keyField)

        col.addView(label(t("models_label")))
        modelField = field(
            t("models_hint"),
            prefs.getString("model", "gemini-3.8-flash, gemini-2.5-flash-lite")
                ?: "gemini-3.8-flash, gemini-2.5-flash-lite"
        )
        col.addView(modelField)

        // Traducir a (lista)
        col.addView(label(t("target_label")))
        langSpinner = Spinner(this)
        langSpinner.adapter = adapter(langList.map { Langs.label(it) })
        val target = Langs.find(prefs.getString("lang", null)) ?: Langs.systemDefault()
        langSpinner.setSelection(langList.indexOfFirst { it.english == target.english }.coerceAtLeast(0))
        col.addView(langSpinner)

        // Idiomas a ignorar
        col.addView(label(t("ignore_label")))
        ignored = (prefs.getString("ignore", "") ?: "")
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        ignoreBtn = Button(this).apply {
            isAllCaps = false
            setOnClickListener { showIgnoreDialog() }
        }
        col.addView(ignoreBtn)
        refreshIgnoreBtn()

        // Modo + prompt
        col.addView(label(t("mode_label")))
        modeSpinner = Spinner(this)
        modeSpinner.adapter = adapter(Modes.keys.map { t(it) })
        col.addView(modeSpinner)
        modeDesc = TextView(this).apply {
            textSize = 12f
            setPadding(dp(4), 0, 0, 0)
        }
        col.addView(modeDesc)

        promptLabel = label("")
        col.addView(promptLabel)
        promptField = EditText(this).apply {
            setSingleLine(false)
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        col.addView(promptField)

        extraText = prefs.getString("prompt_extra", "") ?: ""
        customText = prefs.getString("prompt_custom", "") ?: ""
        curMode = (prefs.getInt("mode", Modes.NORMAL)).coerceIn(0, Modes.keys.size - 1)
        applyMode(curMode, false)
        modeSpinner.setSelection(curMode)
        modeSpinner.onItemSelectedListener = onPick { pos ->
            if (pos != curMode) applyMode(pos, true)
        }

        // Idioma de la app
        col.addView(label(t("app_lang")))
        val uiSpin = Spinner(this)
        uiSpin.adapter = adapter(Strings.supported.map { it.second })
        uiSpin.setSelection(Strings.supported.indexOfFirst { it.first == Strings.code(this) }.coerceAtLeast(0))
        uiSpin.onItemSelectedListener = onPick { pos ->
            val code = Strings.supported[pos].first
            if (code != Strings.code(this)) {
                saveAll()
                prefs.edit().putString("ui", code).apply()
                recreate()
            }
        }
        col.addView(uiSpin)

        val btn = Button(this).apply {
            text = t("save_start")
            setOnClickListener {
                saveAll()
                begin()
            }
        }
        col.addView(btn)

        status = TextView(this).apply { setPadding(0, pad, 0, 0) }
        col.addView(status)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun stash() {
        val s = promptField.text.toString()
        if (curMode == Modes.CUSTOM) customText = s else extraText = s
    }

    private fun applyMode(pos: Int, store: Boolean) {
        if (store) stash()
        curMode = pos
        val custom = pos == Modes.CUSTOM
        promptField.setText(if (custom) customText else extraText)
        promptLabel.text = t(if (custom) "prompt_label_custom" else "prompt_label_extra")
        promptField.hint = t(if (custom) "prompt_hint_custom" else "prompt_hint_extra")
        modeDesc.text = t(Modes.descKeys[pos])
    }

    private fun refreshIgnoreBtn() {
        ignoreBtn.text = if (ignored.isEmpty()) {
            t("ignore_none")
        } else {
            val names = ignored.mapNotNull { Langs.find(it) }.joinToString(", ") { it.native }
            Strings.f(this, "ignore_prefix", names)
        }
    }

    private fun showIgnoreDialog() {
        val items = langList.map { Langs.label(it) }.toTypedArray()
        val checked = BooleanArray(langList.size) { langList[it].english in ignored }
        AlertDialog.Builder(this)
            .setTitle(t("ignore_dialog"))
            .setMultiChoiceItems(items, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton(t("ok")) { _, _ ->
                ignored = langList.filterIndexed { i, _ -> checked[i] }
                    .map { it.english }.toMutableSet()
                refreshIgnoreBtn()
            }
            .show()
    }

    private fun saveAll() {
        if (!::keyField.isInitialized) return
        stash()
        val target = langList[langSpinner.selectedItemPosition.coerceIn(0, langList.size - 1)]
        prefs.edit()
            .putString("key", keyField.text.toString().trim())
            .putString("model", modelField.text.toString().trim())
            .putString("lang", target.english)
            .putString("ignore", ignored.joinToString(","))
            .putInt("mode", curMode)
            .putString("prompt_extra", extraText)
            .putString("prompt_custom", customText)
            .apply()
    }

    private fun begin() {
        if (keyField.text.toString().trim().isEmpty()) {
            status.text = t("missing_key")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            status.text = t("need_overlay")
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
        if (requestCode == reqNotif && ::keyField.isInitialized) begin()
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
                status.text = t("no_capture_perm")
            }
        }
    }
}
