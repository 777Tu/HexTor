package com.example.data.tempemail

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
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class TempEmailMessage(
    val id: String,
    val from: String,
    val subject: String,
    val intro: String,
)

data class TempEmailSession(
    val address: String,
    val token: String,
    val messages: List<TempEmailMessage> = emptyList(),
    val statusNote: String = "Ready",
    val errorMessage: String? = null,
)

data class TempMailSiteShortcut(
    val title: String,
    val subtitle: String,
    val url: String,
)

class TempEmailRepository {
    private val rng = SecureRandom()

    val tempGmailShortcuts = listOf(
        TempMailSiteShortcut(
            title = "Emailnator (Temp Gmail)",
            subtitle = "Generates disposable @gmail.com aliases",
            url = "https://www.emailnator.com/",
        ),
        TempMailSiteShortcut(
            title = "SmailPro (Temp Gmail)",
            subtitle = "Temporary Gmail & Outlook inbox",
            url = "https://smailpro.com/temporary-email",
        ),
        TempMailSiteShortcut(
            title = "Temp-Mail.org",
            subtitle = "Instant anonymous burner inbox",
            url = "https://temp-mail.org/",
        ),
    )

    private fun buildClient(localRelayPort: Int): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
        if (localRelayPort > 0) {
            builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localRelayPort)))
        }
        return builder.build()
    }

    suspend fun createLiveDisposableInbox(localRelayPort: Int): TempEmailSession = withContext(Dispatchers.IO) {
        try {
            val client = buildClient(localRelayPort)
            val domReq = Request.Builder()
                .url("https://api.mail.tm/domains")
                .header("Accept", "application/json")
                .build()

            val domain = client.newCall(domReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext TempEmailSession(
                        address = "",
                        token = "",
                        errorMessage = "Mail.tm returned HTTP ${resp.code}",
                    )
                }
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                if (arr.length() == 0) "" else arr.getJSONObject(0).optString("domain")
            }

            if (domain.isBlank()) {
                return@withContext TempEmailSession(
                    address = "",
                    token = "",
                    errorMessage = "No disposable mail domains available right now",
                )
            }

            val suffix = (1..8).map { "abcdefghjkmnpqrstuvwxyz23456789"[rng.nextInt(31)] }.joinToString("")
            val address = "hx_$suffix@$domain"
            val password = "Hx!${suffix}99#"
            val credsJson = JSONObject()
                .put("address", address)
                .put("password", password)
                .toString()

            val jsonMedia = "application/json; charset=utf-8".toMediaType()
            val accReq = Request.Builder()
                .url("https://api.mail.tm/accounts")
                .post(credsJson.toRequestBody(jsonMedia))
                .build()

            client.newCall(accReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext TempEmailSession(
                        address = "",
                        token = "",
                        errorMessage = "Could not create temp mailbox (HTTP ${resp.code})",
                    )
                }
            }

            val tokenReq = Request.Builder()
                .url("https://api.mail.tm/token")
                .post(credsJson.toRequestBody(jsonMedia))
                .build()

            val token = client.newCall(tokenReq).execute().use { resp ->
                if (!resp.isSuccessful) "" else JSONObject(resp.body?.string().orEmpty()).optString("token")
            }

            if (token.isBlank()) {
                return@withContext TempEmailSession(
                    address = address,
                    token = "",
                    errorMessage = "Created $address, but token auth failed",
                )
            }

            TempEmailSession(
                address = address,
                token = token,
                statusNote = "Live inbox active • copied to clipboard",
            )
        } catch (e: Exception) {
            TempEmailSession(
                address = "",
                token = "",
                errorMessage = e.localizedMessage ?: "Failed to generate temp inbox",
            )
        }
    }

    suspend fun refreshInbox(session: TempEmailSession, localRelayPort: Int): TempEmailSession = withContext(Dispatchers.IO) {
        if (session.token.isBlank()) return@withContext session
        try {
            val client = buildClient(localRelayPort)
            val req = Request.Builder()
                .url("https://api.mail.tm/messages")
                .header("Authorization", "Bearer ${session.token}")
                .header("Accept", "application/json")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext session.copy(errorMessage = "Inbox refresh HTTP ${resp.code}")
                }
                val arr = JSONArray(resp.body?.string().orEmpty())
                val msgs = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val fromObj = obj.optJSONObject("from")
                        val fromAddr = fromObj?.optString("address").orEmpty().ifBlank { "unknown" }
                        add(
                            TempEmailMessage(
                                id = obj.optString("id"),
                                from = fromAddr,
                                subject = obj.optString("subject", "(No subject)"),
                                intro = obj.optString("intro", ""),
                            ),
                        )
                    }
                }
                session.copy(
                    messages = msgs,
                    statusNote = "${msgs.size} message(s) received",
                    errorMessage = null,
                )
            }
        } catch (e: Exception) {
            session.copy(errorMessage = e.localizedMessage ?: "Refresh failed")
        }
    }
}
