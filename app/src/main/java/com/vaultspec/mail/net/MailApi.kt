package com.vaultspec.mail.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.vaultspec.account.AccountSession
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The Mail API said no: its status, error code and the message to show. */
class MailException(val status: Int, val code: String, message: String) : Exception(message)
class MailOfflineException : IOException("Can't reach VaultSpec Mail. Check your connection.")

/**
 * Talks to the Mail API with the account's session, renewing it once when Cloud says it expired. The same as the
 * web's live/api.ts. Only ciphertext and public keys cross this line.
 */
class MailApi(
    baseUrl: String,
    private val session: () -> AccountSession,
    private val renew: suspend (AccountSession) -> AccountSession,
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(60, TimeUnit.SECONDS).build(),
) {
    private val base = baseUrl.trimEnd('/')
    private val jsonType = "application/json".toMediaType()

    private suspend fun send(method: String, path: String, body: JsonElement?) = withContextIO {
        val payload = body?.toString()?.toRequestBody(jsonType)
        val request = Request.Builder().url(base + path)
            // GET and DELETE carry no body (Fastify rejects an empty one labelled JSON); others send {} at least
            .method(method, payload ?: if (method == "GET" || method == "DELETE") null else "{}".toRequestBody(jsonType))
            .header("Authorization", "Bearer ${session().accessToken}")
            .build()
        try { http.newCall(request).execute() } catch (e: IOException) { throw MailOfflineException() }
    }

    private suspend fun go(method: String, path: String, body: JsonElement?): ByteArray {
        var res = send(method, path, body)
        if (res.code == 401) {
            res.close()
            renew(session())
            res = send(method, path, body)
        }
        return res.use {
            val bytes = withContext(Dispatchers.IO) { it.body?.bytes() ?: ByteArray(0) }
            if (!it.isSuccessful) {
                val e = runCatching { Json.parseToJsonElement(bytes.decodeToString()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
                throw MailException(it.code, e["error"]?.jsonPrimitive?.contentOrNull ?: "error",
                                    e["message"]?.jsonPrimitive?.contentOrNull ?: "Mail returned ${it.code}")
            }
            bytes
        }
    }

    suspend fun json(method: String, path: String, body: JsonElement? = null): JsonElement =
        Json.parseToJsonElement(go(method, path, body).decodeToString().ifBlank { "{}" })

    suspend fun bytes(path: String): ByteArray = go("GET", path, null)

    private suspend fun <T> withContextIO(block: () -> T): T = withContext(Dispatchers.IO) { block() }
}
