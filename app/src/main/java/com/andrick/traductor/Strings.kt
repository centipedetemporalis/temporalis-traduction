package com.andrick.traductor

import android.content.Context
import java.util.Locale

/** Textos de la interfaz en los idiomas soportados. Para añadir un idioma: agrega un mapa y su entrada en `supported`. */
object Strings {

    val supported = listOf("es" to "Español", "en" to "English", "ru" to "Русский")

    fun systemSupported(): String? {
        val c = Locale.getDefault().language
        return supported.firstOrNull { it.first == c }?.first
    }

    fun code(ctx: Context): String =
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).getString("ui", null)
            ?: systemSupported() ?: "en"

    fun t(ctx: Context, k: String): String {
        val m = when (code(ctx)) {
            "es" -> es
            "ru" -> ru
            else -> en
        }
        return m[k] ?: en[k] ?: k
    }

    fun f(ctx: Context, k: String, vararg a: Any?): String = String.format(t(ctx, k), *a)

    private val es = mapOf(
        "app_title" to "Traductor contextual",
        "app_lang" to "Idioma de la app",
        "api_label" to "API key de Gemini (gratis en aistudio.google.com)",
        "api_hint" to "Pega tu API key",
        "models_label" to "Modelos (en orden, separados por coma)",
        "models_hint" to "Modelo",
        "target_label" to "Traducir a",
        "ignore_label" to "Idiomas a ignorar (no se traducen)",
        "ignore_none" to "Ninguno (solo se omite el idioma de destino)",
        "ignore_prefix" to "Ignorando: %s",
        "ignore_dialog" to "Idiomas a ignorar",
        "ok" to "Aceptar",
        "mode_label" to "Modo de traducción",
        "mode_normal" to "Normal",
        "mode_informal" to "Informal / coloquial",
        "mode_explain" to "Con explicaciones",
        "mode_custom" to "Personalizado",
        "desc_normal" to "Traducción natural y neutra.",
        "desc_informal" to "Suena como chat entre amigos: coloquial, con jerga y el tono emocional intacto.",
        "desc_explain" to "Traduce y añade notas breves (💡) sobre expresiones raras o con doble sentido.",
        "desc_custom" to "Tú escribes las instrucciones abajo; reemplazan las reglas del modo.",
        "prompt_label_extra" to "Instrucciones extra (opcional)",
        "prompt_hint_extra" to "Ej.: ella es mi pareja, usa tono cariñoso",
        "prompt_label_custom" to "Tu prompt personalizado",
        "prompt_hint_custom" to "Ej.: Traduce y dime qué quiso decir realmente en cada mensaje",
        "save_start" to "Guardar e iniciar",
        "missing_key" to "Falta la API key.",
        "need_overlay" to "Activa \"Mostrar sobre otras apps\" para esta app, vuelve y pulsa Iniciar otra vez.",
        "no_capture_perm" to "Sin permiso de captura, no puedo funcionar.",
        "notif_title" to "Traductor contextual",
        "notif_text" to "Toca aquí para traducir la pantalla",
        "notif_stop" to "Detener",
        "notif_mode" to "Modo: %s",
        "panel_title" to "Traducción · %s",
        "panel_no_capture" to "Todavía no hay captura. Mueve algo en pantalla y vuelve a intentarlo.",
        "panel_translating" to "Traduciendo…",
        "nothing" to "Nada que traducir",
        "err_nomodel" to "Falta el nombre del modelo.",
        "err_unknown" to "Error desconocido",
        "err_net_generic" to "Error de red: %s",
        "err_net" to "Error de red con %s: %s",
        "err_rate" to "Límite gratuito alcanzado en %s. Espera un rato e intenta de nuevo.",
        "err_key" to "La API key no es válida o no tiene permiso. Revísala en la app.\n\n(%s)",
        "err_model" to "El modelo %s no existe. Cambia el nombre en la app.\n\n(%s)",
        "err_busy" to "%s está saturado en este momento. Intenta de nuevo en un momento.",
        "err_other" to "Error %d (%s)\n%s",
        "err_blocked" to "Sin respuesta (puede que el contenido haya sido bloqueado)."
    )

    private val en = mapOf(
        "app_title" to "Contextual Translator",
        "app_lang" to "App language",
        "api_label" to "Gemini API key (free at aistudio.google.com)",
        "api_hint" to "Paste your API key",
        "models_label" to "Models (in order, comma-separated)",
        "models_hint" to "Model",
        "target_label" to "Translate to",
        "ignore_label" to "Languages to ignore (not translated)",
        "ignore_none" to "None (only the target language is skipped)",
        "ignore_prefix" to "Ignoring: %s",
        "ignore_dialog" to "Languages to ignore",
        "ok" to "OK",
        "mode_label" to "Translation mode",
        "mode_normal" to "Normal",
        "mode_informal" to "Casual / informal",
        "mode_explain" to "With explanations",
        "mode_custom" to "Custom",
        "desc_normal" to "Natural, neutral translation.",
        "desc_informal" to "Sounds like a chat between friends: colloquial, with slang and the emotional tone intact.",
        "desc_explain" to "Translates and adds short notes (💡) about unusual or ambiguous expressions.",
        "desc_custom" to "You write the instructions below; they replace the mode's rules.",
        "prompt_label_extra" to "Extra instructions (optional)",
        "prompt_hint_extra" to "E.g.: she is my partner, use an affectionate tone",
        "prompt_label_custom" to "Your custom prompt",
        "prompt_hint_custom" to "E.g.: Translate and tell me what each message really meant",
        "save_start" to "Save and start",
        "missing_key" to "The API key is missing.",
        "need_overlay" to "Enable \"Display over other apps\" for this app, come back and tap Start again.",
        "no_capture_perm" to "No screen capture permission, I can't work.",
        "notif_title" to "Contextual Translator",
        "notif_text" to "Tap here to translate the screen",
        "notif_stop" to "Stop",
        "notif_mode" to "Mode: %s",
        "panel_title" to "Translation · %s",
        "panel_no_capture" to "No capture yet. Move something on screen and try again.",
        "panel_translating" to "Translating…",
        "nothing" to "Nothing to translate",
        "err_nomodel" to "The model name is missing.",
        "err_unknown" to "Unknown error",
        "err_net_generic" to "Network error: %s",
        "err_net" to "Network error with %s: %s",
        "err_rate" to "Free limit reached on %s. Wait a while and try again.",
        "err_key" to "The API key is invalid or lacks permission. Check it in the app.\n\n(%s)",
        "err_model" to "The model %s does not exist. Change the name in the app.\n\n(%s)",
        "err_busy" to "%s is overloaded right now. Try again in a moment.",
        "err_other" to "Error %d (%s)\n%s",
        "err_blocked" to "No response (the content may have been blocked)."
    )

    private val ru = mapOf(
        "app_title" to "Контекстный переводчик",
        "app_lang" to "Язык приложения",
        "api_label" to "API-ключ Gemini (бесплатно на aistudio.google.com)",
        "api_hint" to "Вставьте API-ключ",
        "models_label" to "Модели (по порядку, через запятую)",
        "models_hint" to "Модель",
        "target_label" to "Переводить на",
        "ignore_label" to "Языки, которые не переводить",
        "ignore_none" to "Никакие (пропускается только язык перевода)",
        "ignore_prefix" to "Игнорировать: %s",
        "ignore_dialog" to "Языки, которые не переводить",
        "ok" to "ОК",
        "mode_label" to "Режим перевода",
        "mode_normal" to "Обычный",
        "mode_informal" to "Неформальный / разговорный",
        "mode_explain" to "С пояснениями",
        "mode_custom" to "Свой промпт",
        "desc_normal" to "Естественный нейтральный перевод.",
        "desc_informal" to "Звучит как переписка друзей: разговорно, со сленгом и сохранением эмоций.",
        "desc_explain" to "Переводит и добавляет короткие заметки (💡) о необычных или многозначных выражениях.",
        "desc_custom" to "Вы сами пишете инструкции ниже; они заменяют правила режима.",
        "prompt_label_extra" to "Дополнительные инструкции (необязательно)",
        "prompt_hint_extra" to "Напр.: это моя девушка, тон нежный",
        "prompt_label_custom" to "Ваш промпт",
        "prompt_hint_custom" to "Напр.: Переведи и объясни, что на самом деле имелось в виду",
        "save_start" to "Сохранить и запустить",
        "missing_key" to "Не указан API-ключ.",
        "need_overlay" to "Включите «Поверх других приложений» для этого приложения, вернитесь и нажмите «Запустить» ещё раз.",
        "no_capture_perm" to "Нет разрешения на захват экрана, приложение не сможет работать.",
        "notif_title" to "Контекстный переводчик",
        "notif_text" to "Нажмите, чтобы перевести экран",
        "notif_stop" to "Остановить",
        "notif_mode" to "Режим: %s",
        "panel_title" to "Перевод · %s",
        "panel_no_capture" to "Снимка пока нет. Подвигайте что-нибудь на экране и попробуйте снова.",
        "panel_translating" to "Перевод…",
        "nothing" to "Нечего переводить",
        "err_nomodel" to "Не указано имя модели.",
        "err_unknown" to "Неизвестная ошибка",
        "err_net_generic" to "Ошибка сети: %s",
        "err_net" to "Ошибка сети с %s: %s",
        "err_rate" to "Достигнут бесплатный лимит для %s. Подождите немного и повторите.",
        "err_key" to "API-ключ недействителен или не имеет доступа. Проверьте его в приложении.\n\n(%s)",
        "err_model" to "Модель %s не существует. Измените название в приложении.\n\n(%s)",
        "err_busy" to "%s сейчас перегружена. Повторите через минуту.",
        "err_other" to "Ошибка %d (%s)\n%s",
        "err_blocked" to "Нет ответа (возможно, содержимое заблокировано)."
    )
}
