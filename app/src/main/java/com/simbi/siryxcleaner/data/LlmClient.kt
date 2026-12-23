package com.simbi.siryxcleaner.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * SiryxCleaner — © Prince Simbi
 * Client minimal pour toute API compatible « OpenAI chat completions » (xAI Grok, Groq, etc.).
 * v3.2 : + transcription audio (Whisper, /audio/transcriptions) pour les vocaux,
 *        + modèles par défaut audio/vision selon le fournisseur (capture console Groq).
 */
object LlmClient {
    class ToolCall(val id: String, val name: String, val args: String)

    class Reply(val content: String?, val toolCalls: List<ToolCall>, val assistantMessage: JSONObject)

    // ---------------------------------------------------------------- Modèles par défaut (v3.2)
    // D'après la console Groq fournie par Prince Simbi :
    //  - Transcription (STT) : Whisper Large v3 / Whisper Large v3 Turbo
    //  - Synthèse vocale (TTS) : Orphee (anglais / arabe saoudien) — NON utilisé ici (lecture, pas écriture)
    //  - Vision : aucun modèle « vision » dédié dans la capture Groq → on utilise le modèle principal
    //    s'il accepte les images, sinon Qwen2.5-VL / Llama vision quand ils sont disponibles côté Groq.
    // Côté xAI : Grok voit les images ; la transcription passe par le même endpoint audio.

    fun isGroq(s: AgentSettings): Boolean = s.baseUrl.contains("groq", ignoreCase = true)

    /** Modèle de transcription utilisé si l'utilisateur n'en a pas choisi un autre. */
    fun defaultAudioModel(s: AgentSettings): String {
        val custom = s.audioModel.trim()
        if (custom.isNotBlank()) return custom
        return if (isGroq(s)) "whisper-large-v3-turbo" else "whisper-large-v3-turbo"
    }

    /**
     * Modèle vision utilisé si l'utilisateur n'en a pas choisi un autre.
     * Correctif v3.3 : sur Groq, le modèle principal (openai/gpt-oss-120b) est un modèle
     * TEXTE SEUL : il rejette les images (« messages[2].content must be a string », erreur 400
     * vue sur la capture de Prince Simbi). Le bon modèle vision Groq, d'après la doc officielle
     * (console.groq.com/docs/vision) et la capture de sa console, est qwen/qwen3.8-27b
     * (texte + image). Côté xAI, Grok voit les images : on garde le modèle principal.
     */
    fun defaultVisionModel(s: AgentSettings): String {
        val custom = s.visionModel.trim()
        if (custom.isNotBlank()) return custom
        return if (isGroq(s)) "qwen/qwen3.8-27b" else s.model.trim()
    }

    /** Modèles vision de secours essayés si le premier choix refuse l'image. */
    fun visionFallbacks(s: AgentSettings): List<String> {
        val first = defaultVisionModel(s)
        val rest = if (isGroq(s)) listOf("qwen/qwen3.8-27b", "meta-models/muse-spark-open")
        else listOf(s.model.trim())
        return (listOf(first) + rest).filter { it.isNotBlank() }.distinct()
    }

    /**
     * Transcription d'un fichier audio (vocal) en texte.
     * Envoie le fichier au modèle Whisper du fournisseur (POST /audio/transcriptions, multipart).
     * Le texte obtenu est ensuite placé dans le champ de saisie : l'utilisateur le modifie
     * s'il veut, PUIS l'envoie à l'agent (flux v3.2 demandé par Prince Simbi).
     */
    fun transcribe(s: AgentSettings, audioFile: File, language: String = "fr"): String {
        val model = defaultAudioModel(s)
        val url = URL(s.baseUrl.trim().trimEnd('/') + "/audio/transcriptions")
        val boundary = "SiryxBoundary" + System.currentTimeMillis()
        val out = ByteArrayOutputStream()
        fun w(str: String) { out.write(str.toByteArray(Charsets.UTF_8)) }
        w("--$boundary\r\n")
        w("Content-Disposition: form-data; name=\"file\"; filename=\"${audioFile.name}\"\r\n")
        w("Content-Type: audio/*\r\n\r\n")
        out.write(audioFile.readBytes())
        w("\r\n--$boundary\r\n")
        w("Content-Disposition: form-data; name=\"model\"\r\n\r\n")
        w(model)
        w("\r\n--$boundary\r\n")
        w("Content-Disposition: form-data; name=\"language\"\r\n\r\n")
        w(language)
        w("\r\n--$boundary\r\n")
        w("Content-Disposition: form-data; name=\"response_format\"\r\n\r\n")
        w("json")
        w("\r\n--$boundary--\r\n")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 30_000
            conn.readTimeout = 180_000
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.setRequestProperty("Authorization", "Bearer ${s.apiKey.trim()}")
            conn.outputStream.use { it.write(out.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = try {
                    val e = JSONObject(text).opt("error")
                    when (e) {
                        is JSONObject -> e.optString("message", text)
                        is String -> e
                        else -> text
                    }
                } catch (_: Exception) { text }
                throw IllegalStateException("Transcription impossible ($code) : ${msg.take(200)}")
            }
            val transcribed = JSONObject(text).optString("text").trim()
            if (transcribed.isBlank()) throw IllegalStateException("Transcription vide : réessaie en parlant plus fort / plus près du micro.")
            return transcribed
        } finally {
            conn.disconnect()
        }
    }

    /** Liste les modèles disponibles : sert à vérifier la clé et à choisir le bon modèle tout seul. */
    fun listModels(baseUrl: String, key: String): List<String> {
        val conn = URL(baseUrl.trim().trimEnd('/') + "/models").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Authorization", "Bearer ${key.trim()}")
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Erreur $code")
            val arr = JSONObject(text).optJSONArray("data") ?: return emptyList()
            return (0 until arr.length()).map { arr.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    }

    /** Vrai uniquement si le message indique explicitement que le modèle ne sait pas appeler des outils. */
    fun isToolRefusal(e: Exception): Boolean {
        val m = (e.message ?: "").lowercase()
        return "tool" in m && listOf(
            "not accepted", "not supported", "unsupported", "not allowed",
            "does not support", "tool_choice is none", "tool choice is none"
        ).any { it in m }
    }

    /** Ne jamais réessayer silencieusement sans outils : une action fichier ne doit pas devenir du texte fictif. */
    fun chat(s: AgentSettings, messages: JSONArray, tools: JSONArray?): Reply = chatOnce(s, messages, tools)

    /**
     * Discussion avec image(s) : envoie le message au modèle VISION (sans outils),
     * avec le contenu multimodal OpenAI (texte + image_url en data URI).
     * Réutilise le même parsing de réponse que [chat].
     */
    fun chatWithImages(s: AgentSettings, text: String, imageDataUris: List<String>, history: JSONArray): Reply {
        val vision = defaultVisionModel(s)
        val content = JSONArray()
        content.put(JSONObject().put("type", "text").put("text", text.ifBlank { "Analyse cette image." }))
        for (uri in imageDataUris) {
            content.put(
                JSONObject().put("type", "image_url")
                    .put("image_url", JSONObject().put("url", uri))
            )
        }
        val msgs = JSONArray()
        for (i in 0 until history.length()) {
            val m = history.getJSONObject(i)
            // On ne renvoie pas les anciennes images de l'historique (trop lourdes) :
            // on garde seulement leur texte.
            if (m.optString("role") == "user" && m.opt("content") is JSONArray) {
                var txt = ""
                val arr = m.optJSONArray("content")
                if (arr != null) for (j in 0 until arr.length()) {
                    val p = arr.getJSONObject(j)
                    if (p.optString("type") == "text") txt += p.optString("text")
                }
                msgs.put(JSONObject().put("role", "user").put("content", txt))
            } else {
                msgs.put(m)
            }
        }
        msgs.put(JSONObject().put("role", "user").put("content", content))
        // Correctif v3.3 : on essaie le modèle vision dans l'ordre (Groq : qwen/qwen3.8-27b
        // d'abord, jamais le modèle texte gpt-oss). Repli automatique sur le suivant si refus.
        val candidates = visionFallbacks(s)
        var last: Exception? = null
        for (cand in candidates) {
            try {
                return chatOnce(s.copy(model = cand), msgs, null)
            } catch (e: Exception) {
                last = e
            }
        }
        throw IllegalStateException(
            "Le modèle vision « $vision » n'a pas accepté l'image (${last?.message?.take(160)}). " +
                "Choisis un modèle qui voit les images dans Réglages → Agent IA → Modèle d'analyse d'images."
        )
    }

    private fun chatOnce(s: AgentSettings, messages: JSONArray, tools: JSONArray?): Reply {
        val url = URL(s.baseUrl.trim().trimEnd('/') + "/chat/completions")
        val body = JSONObject()
            .put("model", s.model.trim())
            .put("messages", messages)
        // Les outils ne sont envoyés QUE si l'appelant les demande (mode agent).
        // Un simple message de discussion ne part jamais avec tools/tool_choice.
        if (tools != null && tools.length() > 0) {
            body.put("tools", tools)
            body.put("tool_choice", "auto")
        }
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 30_000
            conn.readTimeout = 120_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer ${s.apiKey.trim()}")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = try {
                    val e = JSONObject(text).opt("error")
                    when (e) {
                        is JSONObject -> e.optString("message", text)
                        is String -> e
                        else -> text
                    }
                } catch (x: Exception) { text }
                val toolHint = if (tools != null && tools.length() > 0 && code == 400 && "tool" in msg.lowercase()) {
                    " Le modèle/API a rejeté l'appel d'outils. Vérifie que le modèle sélectionné prend en charge les fonctions (par ex. GPT-OSS/Qwen3 sur Groq), puis réessaie. La demande n'a pas été exécutée."
                } else ""
                throw IllegalStateException("Erreur $code : ${msg.take(300)}$toolHint")
            }
            val msg = JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            val content = if (msg.isNull("content")) null else msg.optString("content")
            val calls = ArrayList<ToolCall>()
            val arr = msg.optJSONArray("tool_calls")
            val keep = JSONArray()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val f = c.getJSONObject("function")
                    calls += ToolCall(c.optString("id"), f.optString("name"), f.optString("arguments", "{}"))
                    keep.put(c)
                }
            }
            val assistant = JSONObject().put("role", "assistant").put("content", content ?: "")
            if (keep.length() > 0) assistant.put("tool_calls", keep)
            return Reply(content, calls, assistant)
        } finally {
            conn.disconnect()
        }
    }
}
