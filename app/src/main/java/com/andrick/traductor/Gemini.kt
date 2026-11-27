package com.andrick.traductor

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Gemini {

    private class Resp(val code: Int, val text: String)

    const val NOTHING = "NOTHING_TO_TRANSLATE"

    /**
     * modelsCsv: uno o varios modelos separados por coma; se prueban en orden.
     * target / ignore: nombres de idioma en inglés (ej. "Spanish").
     * mode: ver Modes. custom: texto del usuario (instrucciones extra, o el prompt completo en modo Personalizado).
     */
    fun translate(
        ctx: Context, apiKey: String, modelsCsv: String,
        target: String, ignore: List<String>, mode: Int, custom: String, jpeg: ByteArray
    ): String {
        val models = modelsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (models.isEmpty()) return Strings.t(ctx, "err_nomodel")
        val body = buildBody(buildPrompt(target, ignore, mode, custom), jpeg)

        var last = Strings.t(ctx, "err_unknown")
        for (m in models) {
            var attempt = 0
            while (attempt < 2) {
                val r = try {
                    call(apiKey, m, body)
                } catch (e: Exception) {
                    Resp(-1, e.message ?: "")
                }
                if (r.code in 200..299) return parse(ctx, r.text)
                last = describe(ctx, r.code, r.text, m)
                val retryable = r.code == 503 || r.code == 500 || r.code == 504 || r.code == -1
                if (retryable && attempt == 0) {
                    Thread.sleep(1500)
                    attempt++
                    continue
                }
                break
            }
        }
        return last
    }

    private fun buildPrompt(target: String, ignore: List<String>, mode: Int, custom: String): String {
        val ignored = (listOf(target) + ignore).distinct().joinToString(", ")
        val user = custom.trim()
        val sb = StringBuilder()
        sb.append("You are a contextual translator. The image is a screenshot of a messaging conversation.\n")
        sb.append("Target language: $target.\n")
        sb.append("Ignored languages (messages written in these must be skipped, never translated): $ignored.\n")
        sb.append("Text written in Latin letters that represents an ignored language (transliteration) counts as that language.\n\n")

        sb.append("Rules:\n")
        sb.append("- Translate into $target every visible message that is NOT written in an ignored language.\n")
        sb.append("- Use the rest of the conversation (including skipped messages) as context to convey intent, tone, idioms and real meaning, not a literal word-for-word translation.\n")
        sb.append("- Keep the order in which messages appear (top to bottom) and separate each message with a blank line.\n")
        sb.append("- Skip messages already in an ignored language. Ignore anything that is not a message (status bar, buttons, menus, timestamps).\n")
        sb.append("- No greetings, introductions or reply suggestions. Plain text only: no markdown, no asterisks, no headings.\n")
        sb.append("- If there is nothing to translate, reply exactly: $NOTHING\n\n")

        if (mode == Modes.CUSTOM && user.isNotEmpty()) {
            sb.append("Follow these instructions from the user for how to respond:\n").append(user)
            return sb.toString()
        }

        when (mode) {
            Modes.INFORMAL -> sb.append(
                "Style: translate the way a native speaker would say it in a casual chat. " +
                "Use colloquial wording, natural slang and abbreviations, and keep the emotional tone " +
                "(jokes, affection, irony, sarcasm, teasing) intact. Never sound formal or stiff. " +
                "Output only the translations.\n"
            )
            Modes.EXPLAIN -> sb.append(
                "Style: natural translation. After a translated message, ONLY if it contains slang, an idiom, " +
                "an unusual expression or a word whose meaning changes with the context, add up to 2 short note lines, " +
                "each starting with \"💡 \" followed by the original expression, an equals sign and its brief meaning " +
                "in $target (about 12 words max). Do not annotate ordinary words and do not add notes to messages that need none. " +
                "Example layout:\n" +
                "<translation of message 1>\n" +
                "💡 original expression = brief meaning\n\n" +
                "<translation of message 2>\n"
            )
            else -> sb.append("Style: natural, neutral translation. Output only the translations.\n")
        }
        if (user.isNotEmpty()) {
            sb.append("\nExtra instructions from the user (apply them unless they contradict the rules above):\n").append(user)
        }
        return sb.toString()
    }

    private fun buildBody(prompt: String, jpeg: ByteArray): JSONObject {
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                )
            )
        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("temperature", 0.2))
    }

    private fun call(apiKey: String, model: String, body: JSONObject): Resp {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val c = url.openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 60000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("x-goog-api-key", apiKey)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return Resp(code, text)
    }

    private fun describe(ctx: Context, code: Int, text: String, model: String): String = when (code) {
        -1 -> Strings.f(ctx, "err_net", model, text)
        429 -> Strings.f(ctx, "err_rate", model)
        400, 403 -> Strings.f(ctx, "err_key", text.take(200))
        404 -> Strings.f(ctx, "err_model", model, text.take(200))
        503 -> Strings.f(ctx, "err_busy", model)
        else -> Strings.f(ctx, "err_other", code, model, text.take(300))
    }

    private fun parse(ctx: Context, text: String): String {
        val json = JSONObject(text)
        val ps = json.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (ps != null) {
            for (i in 0 until ps.length()) sb.append(ps.getJSONObject(i).optString("text", ""))
        }
        val out = sb.toString().replace("**", "").trim()
        return when {
            out.isEmpty() -> Strings.t(ctx, "err_blocked")
            out.contains(NOTHING) -> Strings.t(ctx, "nothing")
            else -> out
        }
    }
}
