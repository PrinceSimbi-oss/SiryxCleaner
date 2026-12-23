package com.simbi.siryxcleaner.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * SiryxCleaner — © Prince Simbi
 * Client minimal pour toute API compatible « OpenAI chat completions » (xAI Grok, Groq, etc.).
 */
object LlmClient {
    class ToolCall(val id: String, val name: String, val args: String)

    class Reply(val content: String?, val toolCalls: List<ToolCall>, val assistantMessage: JSONObject)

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

    /** Vrai si le fournisseur refuse les outils pour ce modèle (« tool calling not accepted… »). */
    fun isToolRefusal(e: Exception): Boolean {
        val m = (e.message ?: "").lowercase()
        return "tool" in m && ("not accepted" in m || "not supported" in m || "unsupported" in m ||
            "not allowed" in m || "invalid" in m || "400" in m)
    }

    fun chat(s: AgentSettings, messages: JSONArray, tools: JSONArray?): Reply {
        return try {
            chatOnce(s, messages, tools)
        } catch (e: Exception) {
            // Certains modèles acceptent le chat mais refusent les outils : on retente SANS outils
            // pour que la discussion simple fonctionne toujours (correctif v3.1, point 2).
            if (tools != null && tools.length() > 0 && isToolRefusal(e)) {
                chatOnce(s, messages, null)
            } else {
                throw e
            }
        }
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
                throw IllegalStateException("Erreur $code : ${msg.take(300)}")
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
