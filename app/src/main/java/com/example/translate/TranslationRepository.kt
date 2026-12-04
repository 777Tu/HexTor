package com.example.translate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class TranslateLanguage(val code: String, val label: String) {
    ENGLISH("en", "English"),
    FRENCH("fr", "French"),
    SPANISH("es", "Spanish"),
    GERMAN("de", "German"),
    RUSSIAN("ru", "Russian"),
    CHINESE("zh-CN", "Chinese"),
    ARABIC("ar", "Arabic"),
    PORTUGUESE("pt", "Portuguese"),
    JAPANESE("ja", "Japanese"),
    KOREAN("ko", "Korean"),
    TURKISH("tr", "Turkish"),
    HINDI("hi", "Hindi"),
    YORUBA("yo", "Yoruba"),
    IGBO("ig", "Igbo"),
    HAUSA("ha", "Hausa"),
}

data class TranslationResult(
    val translatedText: String,
    val detectedSourceLang: String = "auto",
    val errorMessage: String? = null,
)

class TranslationRepository {

    suspend fun translateText(
        text: String,
        targetLang: TranslateLanguage,
        localRelayPort: Int,
    ): TranslationResult = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext TranslationResult("")

        try {
            val builder = OkHttpClient.Builder()
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
            if (localRelayPort > 0) {
                builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localRelayPort)))
            }
            val client = builder.build()

            val chunks = splitIntoChunks(clean, 1400)
            val sb = StringBuilder()
            var detectedLang = "auto"

            for (chunk in chunks) {
                val encoded = URLEncoder.encode(chunk, "UTF-8")
                val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${targetLang.code}&dt=t&q=$encoded"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext TranslationResult(
                            translatedText = "",
                            errorMessage = "Translator HTTP ${resp.code}",
                        )
                    }
                    val body = resp.body?.string().orEmpty()
                    val root = JSONArray(body)
                    val sentences = root.optJSONArray(0)
                    if (sentences != null) {
                        for (i in 0 until sentences.length()) {
                            val seg = sentences.optJSONArray(i)
                            val part = seg?.optString(0).orEmpty()
                            sb.append(part)
                        }
                    }
                    val src = root.optString(2)
                    if (src.isNotBlank()) detectedLang = src
                }
            }

            TranslationResult(
                translatedText = sb.toString().trim(),
                detectedSourceLang = detectedLang,
            )
        } catch (e: Exception) {
            TranslationResult(
                translatedText = "",
                errorMessage = e.localizedMessage ?: "Translation failed",
            )
        }
    }

    suspend fun translateSegments(
        segments: List<String>,
        targetLang: TranslateLanguage,
        localRelayPort: Int,
    ): List<String>? {
        if (segments.isEmpty()) return emptyList()
        val marker = "\n[[HX_SEP_99]]\n"
        val joined = segments.joinToString(marker)
        val res = translateText(joined, targetLang, localRelayPort)
        if (res.errorMessage != null || res.translatedText.isBlank()) return null

        val parts = res.translatedText.split(Regex("\\s*\\[\\[\\s*HX_SEP_99\\s*\\]\\]\\s*"))
        if (parts.size == segments.size) return parts

        // Fallback to line-by-line or per-segment batching if separator was altered
        val out = mutableListOf<String>()
        for (seg in segments) {
            val single = translateText(seg, targetLang, localRelayPort)
            out += single.translatedText.ifBlank { seg }
        }
        return out
    }

    private fun splitIntoChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        var idx = 0
        while (idx < text.length) {
            val end = (idx + maxChars).coerceAtMost(text.length)
            result += text.substring(idx, end)
            idx = end
        }
        return result
    }

    companion object {
        fun buildExtractNodesScript(maxNodes: Int = 80): String = """
(function() {
  try {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null);
    const list = [];
    window.__hextorTransNodes = window.__hextorTransNodes || [];
    window.__hextorTransNodes.length = 0;
    let node;
    while ((node = walker.nextNode()) && list.length < $maxNodes) {
      const parent = node.parentElement;
      if (!parent) continue;
      const tag = parent.tagName;
      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'CODE' || tag === 'PRE') continue;
      if (parent.closest && parent.closest('#__hextor_eruda_root')) continue;
      const val = node.nodeValue ? node.nodeValue.trim() : '';
      if (val.length < 3 || /^[\d\W_]+$/.test(val)) continue;
      if (!node.__hxOrigText) node.__hxOrigText = node.nodeValue;
      window.__hextorTransNodes.push(node);
      list.push(val.slice(0, 260));
    }
    return JSON.stringify(list);
  } catch (e) {
    return '[]';
  }
})();
        """.trimIndent()

        fun buildApplyTranslationsScript(translatedList: List<String>): String {
            val jsonArr = JSONArray(translatedList).toString()
            return """
(function() {
  try {
    const arr = $jsonArr;
    const nodes = window.__hextorTransNodes || [];
    for (let i = 0; i < Math.min(arr.length, nodes.length); i++) {
      if (arr[i] && nodes[i]) nodes[i].nodeValue = ' ' + arr[i] + ' ';
    }
  } catch (_) {}
})();
            """.trimIndent()
        }

        fun buildRestoreOriginalScript(): String = """
(function() {
  try {
    const nodes = window.__hextorTransNodes || [];
    for (let i = 0; i < nodes.length; i++) {
      if (nodes[i] && nodes[i].__hxOrigText) {
        nodes[i].nodeValue = nodes[i].__hxOrigText;
      }
    }
  } catch (_) {}
})();
        """.trimIndent()
    }
}
