package com.andrick.traductor

import java.util.Locale

data class Lang(val code: String, val english: String, val native: String)

object Langs {
    val all = listOf(
        Lang("es", "Spanish", "Español"),
        Lang("en", "English", "English"),
        Lang("ru", "Russian", "Русский"),
        Lang("pt", "Portuguese", "Português"),
        Lang("fr", "French", "Français"),
        Lang("de", "German", "Deutsch"),
        Lang("it", "Italian", "Italiano"),
        Lang("uk", "Ukrainian", "Українська"),
        Lang("be", "Belarusian", "Беларуская"),
        Lang("pl", "Polish", "Polski"),
        Lang("cs", "Czech", "Čeština"),
        Lang("bg", "Bulgarian", "Български"),
        Lang("sr", "Serbian", "Српски"),
        Lang("ro", "Romanian", "Română"),
        Lang("hu", "Hungarian", "Magyar"),
        Lang("el", "Greek", "Ελληνικά"),
        Lang("tr", "Turkish", "Türkçe"),
        Lang("kk", "Kazakh", "Қазақша"),
        Lang("ka", "Georgian", "ქართული"),
        Lang("ar", "Arabic", "العربية"),
        Lang("he", "Hebrew", "עברית"),
        Lang("hi", "Hindi", "हिन्दी"),
        Lang("zh", "Chinese (Simplified)", "中文(简体)"),
        Lang("zh-Hant", "Chinese (Traditional)", "中文(繁體)"),
        Lang("ja", "Japanese", "日本語"),
        Lang("ko", "Korean", "한국어"),
        Lang("vi", "Vietnamese", "Tiếng Việt"),
        Lang("th", "Thai", "ไทย"),
        Lang("id", "Indonesian", "Bahasa Indonesia"),
        Lang("nl", "Dutch", "Nederlands"),
        Lang("sv", "Swedish", "Svenska"),
        Lang("no", "Norwegian", "Norsk"),
        Lang("da", "Danish", "Dansk"),
        Lang("fi", "Finnish", "Suomi")
    )

    /** Acepta nombre en inglés, nombre nativo o código (sin distinguir mayúsculas). */
    fun find(s: String?): Lang? {
        if (s.isNullOrBlank()) return null
        val q = s.trim()
        return all.firstOrNull {
            it.english.equals(q, true) || it.native.equals(q, true) || it.code.equals(q, true)
        }
    }

    fun systemDefault(): Lang {
        var c = Locale.getDefault().language
        if (c == "iw") c = "he"
        if (c == "in") c = "id"
        if (c == "nb" || c == "nn") c = "no"
        return all.firstOrNull { it.code == c } ?: all[1]
    }

    fun label(l: Lang): String =
        if (l.native.equals(l.english, true)) l.english else "${l.native} · ${l.english}"
}

object Modes {
    const val NORMAL = 0
    const val INFORMAL = 1
    const val EXPLAIN = 2
    const val CUSTOM = 3

    /** Claves de texto (ver Strings) de cada modo, en el orden de los índices de arriba. */
    val keys = listOf("mode_normal", "mode_informal", "mode_explain", "mode_custom")
    val descKeys = listOf("desc_normal", "desc_informal", "desc_explain", "desc_custom")
}
