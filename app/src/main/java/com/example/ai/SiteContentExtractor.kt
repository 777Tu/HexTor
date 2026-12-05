package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit

data class SubLinkSnippet(
    val url: String,
    val title: String,
    val snippet: String,
    val error: String? = null,
)

data class PageSnapshot(
    val url: String,
    val title: String,
    val metaDescription: String,
    val visibleText: String,
    val formSignals: String,
    val externalScripts: String,
    val prioritizedSubLinks: List<String>,
)

data class SiteContextBundle(
    val snapshot: PageSnapshot,
    val headersPreview: String,
    val subLinks: List<SubLinkSnippet>,
)

object SiteContentExtractor {
    private val highSignalKeywords = listOf(
        "about", "faq", "rule", "escrow", "mirror", "pgp", "verify", "key",
        "contact", "support", "help", "term", "policy", "service", "market",
        "vendor", "shop", "doc", "info", "news", "guide", "how", "canary",
    )
    private val skipKeywords = listOf(
        "logout", "signout", "log-out", "sign-out", "delete", "remove", "unsubscribe",
    )

    fun buildExtractSnapshotScript(): String = """
        (function() {
          try {
            var title = document.title || '';
            var url = location.href || '';
            var metaEl = document.querySelector('meta[name="description"]');
            var metaDesc = metaEl ? (metaEl.getAttribute('content') || '') : '';
            var bodyText = (document.body && (document.body.innerText || document.body.textContent)) || '';
            bodyText = bodyText.replace(/\s+/g, ' ').trim().slice(0, 6000);

            var forms = Array.prototype.slice.call(document.forms || []);
            var pwdInputs = document.querySelectorAll('input[type="password"]').length;
            var hiddenInputs = document.querySelectorAll('input[type="hidden"]').length;
            var formSummary = 'forms=' + forms.length + ', passwordInputs=' + pwdInputs + ', hiddenInputs=' + hiddenInputs;
            if (forms.length > 0) {
              var actions = forms.slice(0, 4).map(function(f) { return f.getAttribute('action') || '(self)'; }).join(', ');
              formSummary += ', actions=[' + actions + ']';
            }

            var scripts = Array.prototype.slice.call(document.querySelectorAll('script[src]'));
            var hostSet = {};
            scripts.forEach(function(s) {
              try {
                var u = new URL(s.src, url);
                if (u.host && u.host !== location.host) hostSet[u.host] = true;
              } catch(e) {}
            });
            var extScripts = Object.keys(hostSet).slice(0, 10).join(', ');

            var links = [];
            var seen = {};
            var anchors = Array.prototype.slice.call(document.querySelectorAll('a[href]'));
            for (var i = 0; i < anchors.length && links.length < 45; i++) {
              var a = anchors[i];
              var href = a.href || '';
              if (!href || (href.indexOf('http://') !== 0 && href.indexOf('https://') !== 0)) continue;
              var clean = href.split('#')[0];
              if (!clean || clean === url.split('#')[0] || seen[clean]) continue;
              seen[clean] = true;
              var txt = (a.innerText || a.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 80);
              links.push({ url: clean, text: txt });
            }

            return JSON.stringify({
              url: url,
              title: title,
              metaDescription: metaDesc,
              visibleText: bodyText,
              formSignals: formSummary,
              externalScripts: extScripts,
              links: links
            });
          } catch (e) {
            return JSON.stringify({ url: location.href || '', title: document.title || '', visibleText: '', links: [] });
          }
        })();
    """.trimIndent()

    fun parseSnapshot(rawEvalResult: String, fallbackUrl: String, maxSubLinks: Int = 4): PageSnapshot {
        return try {
            val unwrapped = if (rawEvalResult.startsWith("\"") && rawEvalResult.endsWith("\"")) {
                JSONTokener(rawEvalResult).nextValue() as? String ?: "{}"
            } else {
                rawEvalResult
            }
            val obj = JSONObject(unwrapped)
            val pageUrl = obj.optString("url").ifBlank { fallbackUrl }
            val parentHost = runCatching { URI(pageUrl).host.orEmpty().lowercase() }.getOrDefault("")
            val rawLinks = obj.optJSONArray("links") ?: JSONArray()

            val scored = mutableListOf<Pair<Int, String>>()
            for (i in 0 until rawLinks.length()) {
                val item = rawLinks.optJSONObject(i) ?: continue
                val linkUrl = item.optString("url").trim()
                val anchorText = item.optString("text").trim()
                if (linkUrl.isBlank()) continue
                val lowerUrl = linkUrl.lowercase()
                val lowerText = anchorText.lowercase()
                if (skipKeywords.any { lowerUrl.contains(it) || lowerText.contains(it) }) continue

                var score = 0
                val linkHost = runCatching { URI(linkUrl).host.orEmpty().lowercase() }.getOrDefault("")
                if (parentHost.isNotBlank() && linkHost == parentHost) score += 30
                if (linkHost.endsWith(".onion")) score += 15
                if (highSignalKeywords.any { lowerUrl.contains(it) || lowerText.contains(it) }) score += 25
                if (anchorText.length in 3..45) score += 5
                scored += score to linkUrl
            }

            val topLinks = scored
                .sortedByDescending { it.first }
                .map { it.second }
                .distinct()
                .take(maxSubLinks)

            PageSnapshot(
                url = pageUrl,
                title = obj.optString("title").trim(),
                metaDescription = obj.optString("metaDescription").trim(),
                visibleText = obj.optString("visibleText").trim(),
                formSignals = obj.optString("formSignals").trim(),
                externalScripts = obj.optString("externalScripts").trim(),
                prioritizedSubLinks = topLinks,
            )
        } catch (_: Exception) {
            PageSnapshot(
                url = fallbackUrl,
                title = fallbackUrl,
                metaDescription = "",
                visibleText = "",
                formSignals = "",
                externalScripts = "",
                prioritizedSubLinks = emptyList(),
            )
        }
    }

    suspend fun fetchSubLinksOverRelay(
        urls: List<String>,
        localRelayPort: Int,
    ): List<SubLinkSnippet> = coroutineScope {
        if (urls.isEmpty()) return@coroutineScope emptyList()
        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(9, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
        if (localRelayPort > 0) {
            clientBuilder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localRelayPort)))
        }
        val client = clientBuilder.build()

        urls.map { linkUrl ->
            async(Dispatchers.IO) {
                fetchSinglePageText(client, linkUrl)
            }
        }.awaitAll()
    }

    private fun fetchSinglePageText(client: OkHttpClient, targetUrl: String): SubLinkSnippet {
        return try {
            val req = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return SubLinkSnippet(
                        url = targetUrl,
                        title = targetUrl,
                        snippet = "",
                        error = "HTTP ${resp.code}",
                    )
                }
                val ctype = resp.header("Content-Type").orEmpty().lowercase()
                if (ctype.isNotBlank() && !ctype.contains("text") && !ctype.contains("html") && !ctype.contains("json") && !ctype.contains("xml")) {
                    return SubLinkSnippet(
                        url = targetUrl,
                        title = targetUrl,
                        snippet = "(Binary / non-text content: $ctype)",
                    )
                }
                val rawHtml = resp.body?.string().orEmpty().take(55_000)
                val extractedTitle = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(rawHtml)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    .orEmpty()
                val plainText = stripHtmlToText(rawHtml).take(1500)
                SubLinkSnippet(
                    url = resp.request.url.toString(),
                    title = extractedTitle.ifBlank { targetUrl },
                    snippet = plainText.ifBlank { "(Empty text body)" },
                )
            }
        } catch (e: Exception) {
            SubLinkSnippet(
                url = targetUrl,
                title = targetUrl,
                snippet = "",
                error = e.localizedMessage ?: "Timed out / unreachable",
            )
        }
    }

    fun stripHtmlToText(html: String): String {
        if (html.isBlank()) return ""
        return html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<noscript[^>]*>.*?</noscript>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
