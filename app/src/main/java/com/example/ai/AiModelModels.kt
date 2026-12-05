package com.example.ai

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AiProviderFormat(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModelId: String,
    val helpText: String,
) {
    OPENAI_COMPATIBLE(
        label = "OpenAI-Compatible (OpenAI / Groq / OpenRouter / DeepSeek)",
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions",
        defaultModelId = "gpt-4o-mini",
        helpText = "Standard Bearer-token /chat/completions endpoint",
    ),
    GEMINI(
        label = "Google Gemini (AI Studio REST)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        defaultModelId = "gemini-2.5-flash",
        helpText = "Uses x-goog-api-key header against Gemini generateContent API",
    ),
    ANTHROPIC(
        label = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1/messages",
        defaultModelId = "claude-sonnet-4-20250514",
        helpText = "Uses x-api-key and anthropic-version headers",
    ),
}

data class AiModelPreset(
    val title: String,
    val provider: AiProviderFormat,
    val baseUrl: String,
    val modelId: String,
)

val BUILT_IN_AI_PRESETS = listOf(
    AiModelPreset(
        title = "Gemini 2.5 Flash",
        provider = AiProviderFormat.GEMINI,
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        modelId = "gemini-2.5-flash",
    ),
    AiModelPreset(
        title = "OpenAI GPT-4o Mini",
        provider = AiProviderFormat.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1/chat/completions",
        modelId = "gpt-4o-mini",
    ),
    AiModelPreset(
        title = "Groq Llama 3.3 70B",
        provider = AiProviderFormat.OPENAI_COMPATIBLE,
        baseUrl = "https://api.groq.com/openai/v1/chat/completions",
        modelId = "llama-3.3-70b-versatile",
    ),
    AiModelPreset(
        title = "OpenRouter Auto",
        provider = AiProviderFormat.OPENAI_COMPATIBLE,
        baseUrl = "https://openrouter.ai/api/v1/chat/completions",
        modelId = "openai/gpt-4o-mini",
    ),
    AiModelPreset(
        title = "DeepSeek Chat",
        provider = AiProviderFormat.OPENAI_COMPATIBLE,
        baseUrl = "https://api.deepseek.com/chat/completions",
        modelId = "deepseek-chat",
    ),
    AiModelPreset(
        title = "Claude Sonnet",
        provider = AiProviderFormat.ANTHROPIC,
        baseUrl = "https://api.anthropic.com/v1/messages",
        modelId = "claude-sonnet-4-20250514",
    ),
)

data class AiModelProfile(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val provider: AiProviderFormat,
    val baseUrl: String,
    val modelId: String,
    val apiKey: String,
)

data class AiConfigState(
    val models: List<AiModelProfile> = emptyList(),
    val activeModelId: String? = null,
    val routeAiThroughTor: Boolean = false,
    val floatingAiButtonEnabled: Boolean = true,
) {
    val activeModel: AiModelProfile?
        get() = models.firstOrNull { it.id == activeModelId } ?: models.firstOrNull()
}

object AiConfigSerializer {
    fun encodeModels(models: List<AiModelProfile>): String {
        val arr = JSONArray()
        models.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("provider", m.provider.name)
                    put("baseUrl", m.baseUrl)
                    put("modelId", m.modelId)
                    put("apiKey", m.apiKey)
                },
            )
        }
        return arr.toString()
    }

    fun decodeModels(raw: String?): List<AiModelProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val apiKey = obj.optString("apiKey").trim()
                    if (title.isBlank() || apiKey.isBlank()) continue
                    val provider = runCatching {
                        AiProviderFormat.valueOf(obj.optString("provider", AiProviderFormat.OPENAI_COMPATIBLE.name))
                    }.getOrDefault(AiProviderFormat.OPENAI_COMPATIBLE)
                    add(
                        AiModelProfile(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            provider = provider,
                            baseUrl = obj.optString("baseUrl").ifBlank { provider.defaultBaseUrl },
                            modelId = obj.optString("modelId").ifBlank { provider.defaultModelId },
                            apiKey = apiKey,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
