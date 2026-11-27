package com.andrick.traductor

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Gemini {

    private class Resp(val code: Int, val text: String)

    /** modelsCsv: uno o varios modelos separados por coma; se prueban en orden. */
    fun translate(apiKey: String, modelsCsv: String, lang: String, jpeg: ByteArray): String {
        val models = modelsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (models.isEmpty()) return "Falta el nombre del modelo."
        val body = buildBody(lang, jpeg)

        var last = "Error desconocido"
        for (m in models) {
            var attempt = 0
            while (attempt < 2) {
                val r = try {
                    call(apiKey, m, body)
                } catch (e: Exception) {
                    Resp(-1, e.message ?: "")
                }
                if (r.code in 200..299) return parse(r.text)
                last = describe(r.code, r.text, m)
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

    private fun buildBody(lang: String, jpeg: ByteArray): JSONObject {
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val prompt = """
Eres un traductor contextual. La imagen es una captura de pantalla de una conversación de mensajería.
Traduce al $lang los mensajes visibles que NO estén ya en $lang, usando el resto de la conversación como contexto para transmitir la intención, el tono, los modismos y el sentido real, no una traducción literal palabra por palabra.
Reglas: responde SOLO con las traducciones, un mensaje por línea y en el orden en que aparecen (de arriba hacia abajo). No agregues saludos, introducciones, explicaciones, notas ni sugerencias de respuesta. Omite los mensajes que ya están en $lang. Ignora cualquier texto que no sea parte de los mensajes (barras de estado, botones, menús). Si no hay nada que traducir, responde exactamente: Nada que traducir
""".trimIndent()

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

    private fun describe(code: Int, text: String, model: String): String = when (code) {
        -1 -> "Error de red con $model: $text"
        429 -> "Límite gratuito alcanzado en $model. Espera un rato e intenta de nuevo."
        400, 403 -> "La API key no es válida o no tiene permiso. Revísala en la app.\n\n(${text.take(200)})"
        404 -> "El modelo $model no existe. Cambia el nombre en la app.\n\n(${text.take(200)})"
        503 -> "$model está saturado en este momento. Intenta de nuevo en un momento."
        else -> "Error $code ($model)\n${text.take(300)}"
    }

    private fun parse(text: String): String {
        val json = JSONObject(text)
        val ps = json.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (ps != null) {
            for (i in 0 until ps.length()) sb.append(ps.getJSONObject(i).optString("text", ""))
        }
        val out = sb.toString().trim()
        return if (out.isEmpty()) "Sin respuesta (puede que el contenido haya sido bloqueado)." else out
    }
}
