package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class AiChatMessage(
    val role: String, // "user" or "assistant"
    val text: String,
    val isError: Boolean = false,
)

object MultiModelAiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun buildSystemPrompt(context: SiteContextBundle): String {
        val snap = context.snapshot
        return buildString {
            appendLine("You are HexTor Site Intel, a sharp cybersecurity and web intelligence analyst.")
            appendLine("Analyze the website below using the main page content, technical signals, and linked sub-page contents fetched behind the scenes.")
            appendLine("When first asked to analyze, always structure your response clearly with these sections:")
            appendLine("1. What This Site Is About")
            appendLine("2. Site Plan, Strategy & How It Operates")
            appendLine("3. Scam, Phishing & Safety Risk Assessment (cite specific clues, red flags, forms, scripts, or legit indicators)")
            appendLine("For follow-up questions, answer directly and concisely from the fetched page + sub-page evidence. Never invent facts not present in the context.")
            appendLine()
            appendLine("=== PARENT PAGE ===")
            appendLine("URL: ${snap.url}")
            if (snap.title.isNotBlank()) appendLine("Title: ${snap.title}")
            if (snap.metaDescription.isNotBlank()) appendLine("Meta Description: ${snap.metaDescription}")
            if (snap.formSignals.isNotBlank()) appendLine("Forms/Inputs: ${snap.formSignals}")
            if (snap.externalScripts.isNotBlank()) appendLine("External Script Hosts: ${snap.externalScripts}")
            if (context.headersPreview.isNotBlank()) {
                appendLine("HTTP Headers Preview:")
                appendLine(context.headersPreview.take(1200))
            }
            appendLine("Visible Main Content:")
            appendLine(snap.visibleText.ifBlank { "(No visible text extracted)" })

            if (context.subLinks.isNotEmpty()) {
                appendLine()
                appendLine("=== LINKED SUB-PAGES FETCHED (${context.subLinks.size}) ===")
                context.subLinks.forEachIndexed { idx, sub ->
                    appendLine("[Sub-Page ${idx + 1}] ${sub.title} (${sub.url})")
                    if (sub.error != null) {
                        appendLine("Fetch status: unreachable (${sub.error})")
                    } else {
                        appendLine(sub.snippet)
                    }
                    appendLine()
                }
            }
        }
    }

    suspend fun sendChat(
        model: AiModelProfile,
        systemPrompt: String,
        history: List<AiChatMessage>,
        routeViaTor: Boolean,
        localRelayPort: Int,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val builder = OkHttpClient.Builder()
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
            if (routeViaTor && localRelayPort > 0) {
                builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localRelayPort)))
            }
            val client = builder.build()

            val responseText = when (model.provider) {
                AiProviderFormat.OPENAI_COMPATIBLE -> callOpenAiCompatible(client, model, systemPrompt, history)
                AiProviderFormat.GEMINI -> callGeminiRest(client, model, systemPrompt, history)
                AiProviderFormat.ANTHROPIC -> callAnthropicRest(client, model, systemPrompt, history)
            }
            Result.success(responseText)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callOpenAiCompatible(
        client: OkHttpClient,
        model: AiModelProfile,
        systemPrompt: String,
        history: List<AiChatMessage>,
    ): String {
        val rawBase = model.baseUrl.trim().trimEnd('/')
        val endpoint = when {
            rawBase.endsWith("/chat/completions") || rawBase.endsWith("/completions") -> rawBase
            rawBase.endsWith("/v1") || rawBase.endsWith("/openai/v1") -> "$rawBase/chat/completions"
            else -> rawBase
        }

        val messagesArr = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.filter { !it.isError }.forEach { msg ->
                put(JSONObject().put("role", msg.role).put("content", msg.text))
            }
        }
        val payload = JSONObject()
            .put("model", model.modelId.trim())
            .put("messages", messagesArr)
            .put("temperature", 0.3)

        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${model.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${extractApiError(raw)}")
            }
            val json = JSONObject(raw)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            if (content.isBlank()) throw IllegalStateException("Empty AI response body")
            return content.trim()
        }
    }

    private fun callGeminiRest(
        client: OkHttpClient,
        model: AiModelProfile,
        systemPrompt: String,
        history: List<AiChatMessage>,
    ): String {
        val base = model.baseUrl.trim().trimEnd('/')
        val modelId = model.modelId.trim().removePrefix("models/")
        val endpoint = if (base.contains(":generateContent")) {
            base
        } else {
            "$base/$modelId:generateContent"
        }

        val contents = JSONArray().apply {
            history.filter { !it.isError }.forEach { msg ->
                val geminiRole = if (msg.role == "assistant") "model" else "user"
                put(
                    JSONObject()
                        .put("role", geminiRole)
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.text))),
                )
            }
        }
        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
            )
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.3))

        val req = Request.Builder()
            .url(endpoint)
            .header("x-goog-api-key", model.apiKey.trim())
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${extractApiError(raw)}")
            }
            val json = JSONObject(raw)
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val combined = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }.trim()
            if (combined.isBlank()) throw IllegalStateException("Empty Gemini response")
            return combined
        }
    }

    private fun callAnthropicRest(
        client: OkHttpClient,
        model: AiModelProfile,
        systemPrompt: String,
        history: List<AiChatMessage>,
    ): String {
        val endpoint = model.baseUrl.trim().trimEnd('/').let {
            if (it.endsWith("/messages")) it else "$it/messages"
        }
        val messagesArr = JSONArray().apply {
            history.filter { !it.isError }.forEach { msg ->
                put(JSONObject().put("role", msg.role).put("content", msg.text))
            }
        }
        val payload = JSONObject()
            .put("model", model.modelId.trim())
            .put("max_tokens", 1200)
            .put("system", systemPrompt)
            .put("messages", messagesArr)

        val req = Request.Builder()
            .url(endpoint)
            .header("x-api-key", model.apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${extractApiError(raw)}")
            }
            val json = JSONObject(raw)
            val contentArr = json.optJSONArray("content")
            val combined = buildString {
                if (contentArr != null) {
                    for (i in 0 until contentArr.length()) {
                        val block = contentArr.optJSONObject(i)
                        if (block?.optString("type") == "text") {
                            append(block.optString("text"))
                        }
                    }
                }
            }.trim()
            if (combined.isBlank()) throw IllegalStateException("Empty Claude response")
            return combined
        }
    }

    private fun extractApiError(raw: String): String {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: raw.take(200)
        }.getOrDefault(raw.take(200))
    }
}
