package com.vaultspec.mail.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * What the phone keeps of a mailbox so it opens offline: the message rows exactly as the Mail API sent them (message
 * keys wrapped to the address keys, summaries and state sealed with those message keys), the sealed address keys,
 * and bodies already fetched, still encrypted. Nothing in here can be read without the Mail key. Decrypted summaries
 * live in memory only; a body is decrypted only while it is open. Kept out of backups, erased on sign-out.
 */
class MailStore(root: File, accountId: String) {
    private val dir = File(root, "mail-$accountId").apply { mkdirs() }
    private val bodies = File(dir, "bodies").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class Snapshot(
        val cursor: Long = 0,
        val rows: Map<String, JsonObject> = emptyMap(),
        /** GET /v1/keys as it came: the private keys sealed under the Mail key. */
        val keys: JsonObject? = null,
        /** The sorting settings sealed under the Mail key, and their version. */
        val settings: kotlinx.serialization.json.JsonElement? = null,
        val settingsVersion: Long = 0,
    )

    fun load(): Snapshot = File(dir, ROWS).takeIf { it.exists() }
        ?.let { runCatching { json.decodeFromString(Snapshot.serializer(), it.readText()) }.getOrNull() } ?: Snapshot()

    fun save(s: Snapshot) = write(File(dir, ROWS), json.encodeToString(Snapshot.serializer(), s).toByteArray())

    fun body(id: String): ByteArray? = File(bodies, safe(id)).takeIf { it.exists() }?.readBytes()
    fun saveBody(id: String, sealed: ByteArray) = write(File(bodies, safe(id)), sealed)
    fun dropBody(id: String) { File(bodies, safe(id)).delete() }

    private fun write(f: File, bytes: ByteArray) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    /** Message ids are UUIDs; anything else never becomes a path. */
    private fun safe(id: String) = id.filter { it.isLetterOrDigit() || it == '-' }.ifEmpty { "_" }

    private companion object { const val ROWS = "rows.json" }
}
