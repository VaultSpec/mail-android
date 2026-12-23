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
}
