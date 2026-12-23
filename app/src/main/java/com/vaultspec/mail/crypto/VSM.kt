package com.vaultspec.mail.crypto

import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * VaultSpec Mail format, version 1: a port of vaultspec-mail web/src/crypto/vsm.ts, built only from [VSP].
 *
 * Every message gets a fresh 32-byte message key, wrapped to each recipient address's X-Wing public key. With it the
 * full message (RFC 5322 bytes) is sealed into the body blob, and a summary is sealed into a JSON envelope so the
 * inbox can be listed without downloading bodies. spec/vsm-vectors.json (made by web/scripts/vectors.ts) checks it.
 */
object VSM {
    const val VERSION = VSP.VERSION

    object AAD {
        fun messageKey(messageId: String, keyId: String) = "vsm:v1:message-key:$messageId:$keyId"
        fun body(messageId: String) = "vsm:v1:message:$messageId"
        fun summary(messageId: String) = "vsm:v1:summary:$messageId"
        fun state(messageId: String) = "vsm:v1:state:$messageId"
        fun addressPrivateKeys(address: String) = "vsm:v1:address-private-keys:$address"
        fun settings(userId: String) = "vsm:v1:settings:$userId"
    }

    /** Signed with an address's own keys when they're registered: proves the device holds the private keys. */
    fun addressKeyMessage(address: String, keys: VSP.PublicKeys): ByteArray =
        "vsm:v1:address-key:${address.lowercase()}:".toByteArray() + keys.encoded

    @Serializable
    data class WrappedMessageKey(val v: Int, val keyId: String, val kem: String, val n: String, val c: String)

    fun wrapMessageKey(xwingPublic: ByteArray, messageKey: ByteArray, messageId: String, keyId: String): WrappedMessageKey {
        val (ss, ct) = VSP.xwingEncapsulate(xwingPublic)
        val aad = AAD.messageKey(messageId, keyId)
        val env = VSP.seal(VSP.hkdf(ss, aad), messageKey, aad)
        return WrappedMessageKey(VERSION, keyId, VSP.b64(ct), env.n, env.c)
    }

    fun unwrapMessageKey(xwingSeed: ByteArray, wrapped: WrappedMessageKey, messageId: String): ByteArray {
        if (wrapped.v != VERSION) throw VSP.UnsupportedException()
        val aad = AAD.messageKey(messageId, wrapped.keyId)
        val ss = try { VSP.xwingDecapsulate(xwingSeed, VSP.unb64(wrapped.kem)) } catch (e: IllegalArgumentException) { throw VSP.DecryptionException() }
        return VSP.open(VSP.hkdf(ss, aad), VSP.Envelope(VERSION, wrapped.n, wrapped.c), aad)
    }

    // Body blob: 0x01 | 12-byte nonce | AES-256-GCM ciphertext and tag (the same layout as Pass attachments)
    private const val BODY_FORMAT: Byte = 1

    fun encryptBody(messageKey: ByteArray, raw: ByteArray, messageId: String, nonce: ByteArray = VSP.randomBytes(12)): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(messageKey, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(AAD.body(messageId).toByteArray())
        return byteArrayOf(BODY_FORMAT) + nonce + cipher.doFinal(raw)
    }

    fun decryptBody(messageKey: ByteArray, blob: ByteArray, messageId: String): ByteArray {
        if (blob.size < 29 || blob[0] != BODY_FORMAT) throw VSP.UnsupportedException()
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(messageKey, "AES"), GCMParameterSpec(128, blob, 1, 12))
            cipher.updateAAD(AAD.body(messageId).toByteArray())
            return cipher.doFinal(blob, 13, blob.size - 13)
        } catch (e: AEADBadTagException) {
            throw VSP.DecryptionException()
        }
    }

    // ─── Summaries ───────────────────────────────────────────────────────────

    @Serializable data class Person(val name: String = "", val address: String)
    @Serializable data class Spam(val score: Double? = null, val action: String? = null)
    @Serializable data class Auth(val spf: String? = null, val dkim: String? = null, val dmarc: String? = null, val spoofedVaultSpec: Boolean = false)
    @Serializable data class Bounce(val recipients: List<String> = emptyList(), val status: String? = null, val permanent: Boolean = false)

    @Serializable
    data class Summary(
        val from: Person? = null,
        val to: List<Person> = emptyList(),
        val cc: List<Person> = emptyList(),
        val replyTo: List<Person> = emptyList(),
        val subject: String = "",
        /** ISO 8601, from the Date header. */
        val date: String? = null,
        /** The first ~200 characters of the text. */
        val preview: String = "",
        val size: Long = 0,
        val attachments: Int = 0,
        val messageId: String? = null,
        val inReplyTo: String? = null,
        val references: List<String> = emptyList(),
        val spam: Spam = Spam(),
        /** Which of your addresses it came in on. */
        val deliveredTo: List<String> = emptyList(),
        val listUnsubscribe: String? = null,
        /** Sender checks made when it arrived (outside mail only). */
        val auth: Auth? = null,
        /** A delivery-failure report for something you sent. */
        val bounce: Bounce? = null,
    )

    fun encryptSummary(messageKey: ByteArray, summary: Summary, messageId: String): VSP.Envelope =
        VSP.seal(messageKey, VSP.json.encodeToString(Summary.serializer(), summary).toByteArray(), AAD.summary(messageId))

    fun decryptSummary(messageKey: ByteArray, envelope: VSP.Envelope, messageId: String): Summary =
        VSP.json.decodeFromString(Summary.serializer(), VSP.open(messageKey, envelope, AAD.summary(messageId)).decodeToString())

    /** A message's own state (read, starred, folder, section), sealed with its message key. */
    fun encryptState(messageKey: ByteArray, state: JsonElement, messageId: String): VSP.Envelope =
        VSP.seal(messageKey, state.toString().toByteArray(), AAD.state(messageId))

    fun decryptState(messageKey: ByteArray, envelope: VSP.Envelope, messageId: String): JsonElement =
        VSP.json.parseToJsonElement(VSP.open(messageKey, envelope, AAD.state(messageId)).decodeToString())

    /** The account's Mail settings (sections and rules), shared by every device. */
    fun encryptSettings(key: ByteArray, settings: JsonElement, userId: String): VSP.Envelope =
        VSP.seal(key, settings.toString().toByteArray(), AAD.settings(userId))

    fun decryptSettings(key: ByteArray, envelope: VSP.Envelope, userId: String): JsonElement =
        VSP.json.parseToJsonElement(VSP.open(key, envelope, AAD.settings(userId)).decodeToString())

    // ─── Sending (on the device) ─────────────────────────────────────────────
    // A port of web/src/crypto/vsm.ts: the same bytes for the same message, so copies from either app read the same.

    private fun base64(bytes: ByteArray): String = java.util.Base64.getEncoder().encodeToString(bytes)
    private val ASCII = Regex("^[\\x20-\\x7e]*$")
    /** RFC 2047 for a header value that isn't plain ASCII. */
    private fun word(s: String) = if (ASCII.matches(s)) s else "=?UTF-8?B?${base64(s.toByteArray())}?="
    private fun mailbox(p: Person) = if (p.name.isNotEmpty() && p.name != p.address) "${word(p.name.replace(Regex("[\"\\\\]"), ""))} <${p.address}>" else p.address
    private fun wrap76(s: String) = s.chunked(76).joinToString("") { it + "\r\n" }
    private val DATE = java.time.format.DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss '+0000'", java.util.Locale.US).withZone(java.time.ZoneOffset.UTC)

    class OutFile(val name: String, val type: String, val data: ByteArray)

    class Outgoing(
        val from: Person, val to: List<Person>, val cc: List<Person>, val subject: String, val text: String,
        val date: java.time.Instant, val messageId: String, val inReplyTo: String? = null, val references: List<String> = emptyList(),
        val attachments: List<OutFile> = emptyList(),
        /** Fixed only in tests; a fresh one otherwise. */
        val boundary: String = "vsm-${java.util.UUID.randomUUID()}",
    )

    /** The message as sent: what outside recipients receive, and what every encrypted copy contains. No Bcc header. */
    fun buildMime(m: Outgoing): ByteArray {
        val headers = buildList {
            add("From: ${mailbox(m.from)}")
            add("To: ${m.to.joinToString(", ") { mailbox(it) }}")
            if (m.cc.isNotEmpty()) add("Cc: ${m.cc.joinToString(", ") { mailbox(it) }}")
            add("Subject: ${word(m.subject)}")
            add("Date: ${DATE.format(m.date)}")
            add("Message-ID: ${m.messageId}")
            m.inReplyTo?.let { add("In-Reply-To: $it") }
            if (m.references.isNotEmpty()) add("References: ${m.references.joinToString(" ")}")
            add("MIME-Version: 1.0")
        }
        val text = wrap76(base64(m.text.replace(Regex("\r?\n"), "\r\n").toByteArray()))
        val textPart = "Content-Type: text/plain; charset=utf-8\r\nContent-Transfer-Encoding: base64"
        if (m.attachments.isEmpty()) return ((headers + textPart).joinToString("\r\n") + "\r\n\r\n" + text).toByteArray()

        val parts = mutableListOf("$textPart\r\n\r\n$text")
        for (a in m.attachments) {
            val name = word(a.name.replace(Regex("[\"\\\\\r\n]"), "_"))
            val type = if (Regex("^[\\w.+-]+/[\\w.+-]+$").matches(a.type)) a.type else "application/octet-stream"
            parts += "Content-Type: $type; name=\"$name\"\r\nContent-Disposition: attachment; filename=\"$name\"\r\nContent-Transfer-Encoding: base64\r\n\r\n${wrap76(base64(a.data))}"
        }
        val body = parts.joinToString("\r\n") { "--${m.boundary}\r\n$it" } + "\r\n--${m.boundary}--\r\n"
        return ((headers + "Content-Type: multipart/mixed; boundary=\"${m.boundary}\"").joinToString("\r\n") + "\r\n\r\n" + body).toByteArray()
    }

    fun newMessageId(from: String) = "<${java.util.UUID.randomUUID()}@${from.substringAfterLast('@')}>"

    fun outgoingSummary(m: Outgoing, raw: ByteArray, deliveredTo: List<String>) = Summary(
        from = m.from, to = m.to, cc = m.cc, replyTo = emptyList(), subject = m.subject, date = m.date.toString(),
        preview = m.text.replace(Regex("\\s+"), " ").trim().take(200), size = raw.size.toLong(), attachments = m.attachments.size,
        messageId = m.messageId, inReplyTo = m.inReplyTo, references = m.references, spam = Spam(null, null),
        listUnsubscribe = null, deliveredTo = deliveredTo,
    )

    @Serializable
    data class SealedCopy(val id: String, val kind: String, val wrappedKeys: List<WrappedMessageKey>, val summary: VSP.Envelope,
                          val body: String, val state: VSP.Envelope?)

    /** One encrypted copy of a message for one mailbox: wrapped to its address keys (id to X-Wing public key), with its own message key. */
    fun sealCopy(raw: ByteArray, summary: Summary, keys: List<Pair<String, ByteArray>>, kind: String, state: JsonElement? = null,
                 id: String = java.util.UUID.randomUUID().toString()): SealedCopy {
        val messageKey = VSP.randomBytes(32)
        try {
            return SealedCopy(
                id, kind, keys.map { (keyId, xwing) -> wrapMessageKey(xwing, messageKey, id, keyId) },
                encryptSummary(messageKey, summary, id), VSP.b64(encryptBody(messageKey, raw, id)),
                state?.let { encryptState(messageKey, it, id) },
            )
        } finally { messageKey.fill(0) }
    }
}
