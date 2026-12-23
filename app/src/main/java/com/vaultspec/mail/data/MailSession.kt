package com.vaultspec.mail.data

import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.crypto.VSP
import com.vaultspec.mail.net.MailApi
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Section
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.vaultspec.account.AccountClient
import me.vaultspec.account.AccountSession
import me.vaultspec.account.SignedIn
import me.vaultspec.account.VaultSpecAccount
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime

/**
 * A signed-in mailbox on this phone: the account's Mail key and the address keys it opens. The same steps as the
 * web's live/session.ts, so either can be first on a new account and the other picks up its keys. The server only
 * ever sees the private keys sealed under the Mail key, which itself is sealed under the account key.
 */
class MailSession private constructor(
    session: AccountSession,
    account: StoredAccount,
    /** The account's "mail" product key. In memory while unlocked; on disk only behind biometrics. */
    internal val mailKey: ByteArray,
    private val accounts: AccountClient,
    private val device: Device,
    mailBaseUrl: String,
) {
    class AddressKey(val id: String, val address: String, val keys: VSP.PrivateKeys, val active: Boolean)

    var session = session
        private set
    var account = account
        private set
    private val keys = mutableMapOf<String, AddressKey>()

    /** The encrypted copy on this phone, and what's open of it in memory while unlocked. */
    private val store = device.mailStore(account.id)
    private var snap = store.load()
    private val messageKeys = mutableMapOf<String, ByteArray>()
    private val remoteState = mutableMapOf<String, String>()
    private val files = mutableMapOf<String, List<MimeReader.File>>()
    private var remoteSettings: String? = null

    /** Opened from what's stored because the servers couldn't be reached. The next request that works ends it. */
    var offline = false
        private set

    val api = MailApi(mailBaseUrl, session = { this.session }, renew = { old: AccountSession -> renew(old) })

    /** Active addresses, the main one first. */
    val addresses: List<String> get() = account.active

    /** Addresses that have keys on this account (all of them, once [start] or [resume] finished). */
    val keyedAddresses: Set<String> get() = keys.values.filter { it.active }.map { it.address }.toSet()

    private suspend fun renew(old: AccountSession): AccountSession =
        accounts.refresh(old).also { session = it; device.saveRefreshToken(it.refreshToken) }

    private fun persist() {
        device.saveAccount(account)
        device.saveRefreshToken(session.refreshToken)
    }

    private suspend fun loadKeys() {
        val res = api.json("GET", "/v1/keys").jsonObject
        snap = snap.copy(keys = res)
        store.save(snap)
        openKeys(res)
    }

    /** Opens the sealed address keys with the Mail key (from the server, or the copy kept here when offline). */
    private fun openKeys(res: JsonObject) {
        val list = res.getValue("keys").jsonArray
        for (item in list) {
            val k = item.jsonObject
            val address = k.getValue("address").jsonPrimitive.content
            val sealed = Json.decodeFromJsonElement<VSP.Envelope>(k.getValue("privateKeys"))
            val json = VSP.decryptJson(mailKey, sealed, VSM.AAD.addressPrivateKeys(address))
            val priv = VSP.json.decodeFromJsonElement(VSP.PrivateKeys.Serialized.serializer(), json).keys()
            val id = k.getValue("id").jsonPrimitive.content
            keys[id] = AddressKey(id, address, priv, k["active"]?.jsonPrimitive?.boolean ?: true)
        }
    }

    /** Every address gets keys made here the first time: X-Wing to receive, Ed25519 and ML-DSA-65 to sign the proof. */
    private suspend fun ensureAddressKeys() {
        for (address in addresses) {
            if (keys.values.any { it.address == address && it.active }) continue
            val priv = VSP.PrivateKeys.generate()
            val pub = priv.publicKeys()
            val sealed = VSP.encryptJson(mailKey, VSP.json.encodeToJsonElement(priv.toJson()).jsonObject, VSM.AAD.addressPrivateKeys(address))
            val body = buildJsonObject {
                put("publicKeys", VSP.json.encodeToJsonElement(pub.toJson()))
                put("signature", VSP.json.encodeToJsonElement(VSP.sign(priv, VSM.addressKeyMessage(address, pub))))
                put("privateKeys", VSP.json.encodeToJsonElement(sealed))
            }
            val res = api.json("PUT", "/v1/addresses/${URLEncoder.encode(address, "UTF-8")}/key", body).jsonObject
            val id = res.getValue("id").jsonPrimitive.content
            keys[id] = AddressKey(id, address, priv, true)
        }
    }

    /** Signs this phone out: the session ends at Cloud, and the keys and everything stored here are erased. */
    suspend fun signOut() {
        runCatching { accounts.signOut(session) }
        forget()
        device.eraseAll()
    }

    /** Locks: the keys and everything decrypted leave memory; the session, the encrypted copy and the biometric copy stay. */
    fun forget() {
        mailKey.fill(0)
        keys.clear()
        messageKeys.values.forEach { it.fill(0) }
        messageKeys.clear()
        files.clear()
    }

    // ─── Mail ────────────────────────────────────────────────────────────────

    class Changes(val upserts: List<Message>, val deletes: List<String>)

    private fun messageKey(id: String, row: JsonObject): ByteArray {
        messageKeys[id]?.let { return it }
        val wraps = Json.decodeFromJsonElement<List<VSM.WrappedMessageKey>>(row["wrappedKeys"] ?: kotlinx.serialization.json.JsonArray(emptyList()))
        val wrap = wraps.firstOrNull { keys.containsKey(it.keyId) } ?: throw IllegalStateException("No key on this account opens this message")
        return VSM.unwrapMessageKey(keys.getValue(wrap.keyId).keys.xwing, wrap, id).also { messageKeys[id] = it }
    }

    /** One stored row as the app shows it. The same mapping as the web's toMessage, so both sort it the same way. */
    private fun open(row: JsonObject): Message {
        val id = row.getValue("id").jsonPrimitive.content
        val key = messageKey(id, row)
        val s = VSM.decryptSummary(key, Json.decodeFromJsonElement(row.getValue("summary")), id)
        val st = (row["state"] as? JsonObject)?.let { VSM.decryptState(key, Json.decodeFromJsonElement(it), id).jsonObject }
        val kind = row["kind"]?.jsonPrimitive?.contentOrNull ?: "inbox"
        val sentFrom = row["sentFrom"]?.jsonPrimitive?.contentOrNull
        val spam = s.spam.action in SPAM_ACTIONS
        var from = s.from?.let { person(it) } ?: com.vaultspec.mail.sort.Person("Unknown sender", "")
        // From another VaultSpec account: the server vouches for the sending address, whatever the message claims
        if (sentFrom != null && !from.email.equals(sentFrom, ignoreCase = true)) from = com.vaultspec.mail.sort.Person(sentFrom, sentFrom)
        val folder = st?.get("folder")?.jsonPrimitive?.contentOrNull
            ?: when { kind == "sent" -> "sent"; kind == "draft" -> "drafts"; spam -> "spam"; else -> "inbox" }
        val m = Message(
            id = id, from = from, to = s.to.map(::person), subject = s.subject.ifEmpty { "(No subject)" },
            body = if (s.preview.isNotEmpty()) listOf(s.preview) else emptyList(),
            attachments = List(s.attachments) { Attachment("Attachment", "") },
            date = epoch(s.date) ?: epoch(row["receivedAt"]?.jsonPrimitive?.contentOrNull) ?: System.currentTimeMillis(),
            unread = st?.get("read")?.jsonPrimitive?.booleanOrNull?.not() ?: true,
            starred = st?.get("starred")?.jsonPrimitive?.booleanOrNull ?: false,
            folder = folder, e2e = sentFrom != null, listUnsubscribe = s.listUnsubscribe != null,
            sectionOverride = st?.get("section")?.jsonPrimitive?.contentOrNull,
            kind = kind, auth = s.auth, bounce = s.bounce, messageId = s.messageId, inReplyTo = s.inReplyTo,
            references = s.references, remote = true,
        )
        remoteState[id] = stateOf(m).toString()
        return m
    }

    private fun openAll(rows: Collection<JsonObject>): List<Message> = rows.mapNotNull { row ->
        runCatching { open(row) }.onFailure { android.util.Log.w("VaultSpecMail", "Skipped a message this phone can't open", it) }.getOrNull()
    }

    /** What's stored on this phone, opened: the mailbox shows this straight away, before (or without) the network. */
    fun cached(): List<Message> = openAll(snap.rows.values)

    /** Everything new or changed since the last pull, saved here (still encrypted) as it comes. */
    suspend fun pull(): Changes {
        val upserts = mutableListOf<Message>()
        val deletes = mutableListOf<String>()
        while (true) {
            val page = api.json("GET", "/v1/messages?after=${snap.cursor}&limit=200").jsonObject
            offline = false
            val rows = snap.rows.toMutableMap()
            for (item in page.getValue("messages").jsonArray) {
                val row = item.jsonObject
                val id = row.getValue("id").jsonPrimitive.content
                if (row["deleted"]?.jsonPrimitive?.booleanOrNull == true) {
                    rows.remove(id); store.dropBody(id); remoteState.remove(id); messageKeys.remove(id)?.fill(0); files.remove(id)
                    deletes += id
                    continue
                }
                rows[id] = row
                runCatching { open(row) }.onSuccess { upserts += it }
                    .onFailure { android.util.Log.w("VaultSpecMail", "Skipped a message this phone can't open", it) }
            }
            snap = snap.copy(cursor = page.getValue("cursor").jsonPrimitive.long, rows = rows)
            store.save(snap)
            if (page["more"]?.jsonPrimitive?.booleanOrNull != true) return Changes(upserts, deletes)
        }
    }

    /** The whole message, decrypted and read here. Fetched once; the copy kept on the phone stays encrypted. */
    suspend fun body(id: String): Message {
        val row = snap.rows[id] ?: throw IllegalStateException("Message not stored")
        val key = messageKey(id, row)
        val sealed = store.body(id) ?: api.bytes("/v1/messages/$id/body").also { store.saveBody(id, it) }
        val read = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { MimeReader.read(VSM.decryptBody(key, sealed, id)) }
        files[id] = read.files
        return open(row).copy(
            body = read.body, html = read.html, bodyLoaded = true,
            attachments = read.files.mapIndexed { i, f -> Attachment(f.name, MimeReader.size(f.data.size), f.type, i) },
        )
    }

    /** A decrypted file of an open message, from memory. */
    fun file(id: String, index: Int): MimeReader.File? = files[id]?.getOrNull(index)

    /** A change made here that hasn't reached the server yet (made offline, or its save failed). */
    fun unsaved(m: Message): Boolean = remoteState[m.id]?.let { it != stateOf(m).toString() } ?: false

    /** Read, starred, folder and a hand-moved section, sealed with the message's own key before it leaves. */
    suspend fun saveState(m: Message) {
        val row = snap.rows[m.id] ?: return
        val key = messageKey(m.id, row)
        val st = stateOf(m)
        if (remoteState[m.id] == st.toString()) return
        val sealed = VSM.encryptState(key, st, m.id)
        api.json("PUT", "/v1/messages/${m.id}/state", buildJsonObject { put("state", VSP.json.encodeToJsonElement(sealed)) })
        remoteState[m.id] = st.toString()
        snap = snap.copy(rows = snap.rows + (m.id to JsonObject(row + ("state" to VSP.json.encodeToJsonElement(sealed)))))
        store.save(snap)
    }

    /** Deletes a message for good: the server drops its encrypted body and leaves a tombstone so other devices drop it too. */
    suspend fun remove(id: String) {
        if (!snap.rows.containsKey(id)) return
        api.json("DELETE", "/v1/messages/$id")
        snap = snap.copy(rows = snap.rows - id)
        store.save(snap)
        store.dropBody(id); remoteState.remove(id); messageKeys.remove(id)?.fill(0); files.remove(id)
    }

    // ─── Sorting settings, shared with the web ──────────────────────────────

    class Settings(val sections: List<Section>, val rules: List<Rule>)

    private fun openSettings(sealed: JsonElement?): Settings? {
        if (sealed == null || sealed is JsonNull) return null
        val s = VSM.decryptSettings(mailKey, Json.decodeFromJsonElement(sealed), account.id).jsonObject
        remoteSettings = settingsJson(s.getValue("sections"), s.getValue("rules"))
        return Settings(
            Json { ignoreUnknownKeys = true }.decodeFromJsonElement(ListSerializer(Section.serializer()), s.getValue("sections")),
            Json { ignoreUnknownKeys = true }.decodeFromJsonElement(ListSerializer(Rule.serializer()), s.getValue("rules")),
        )
    }

    /** The stored copy first (works offline), then the server's. */
    fun cachedSettings(): Settings? = runCatching { openSettings(snap.settings) }.getOrNull()

    suspend fun loadSettings(): Settings? {
        val r = api.json("GET", "/v1/settings").jsonObject
        snap = snap.copy(settings = r["settings"], settingsVersion = r["version"]?.jsonPrimitive?.long ?: 0)
        store.save(snap)
        return openSettings(r["settings"])
    }

    /** Saves sections and rules. If another device saved first, this phone's copy wins (they're whole-list edits), as on the web. */
    suspend fun saveSettings(sections: List<Section>, rules: List<Rule>) {
        val sectionsJson = VSP.json.encodeToJsonElement(ListSerializer(Section.serializer()), sections)
        val rulesJson = VSP.json.encodeToJsonElement(ListSerializer(Rule.serializer()), rules)
        val json = settingsJson(sectionsJson, rulesJson)
        if (json == remoteSettings) return
        val sealed = VSP.json.encodeToJsonElement(VSM.encryptSettings(mailKey, buildJsonObject { put("sections", sectionsJson); put("rules", rulesJson) }, account.id))
        repeat(2) {
            try {
                val r = api.json("PUT", "/v1/settings", buildJsonObject { put("settings", sealed); put("version", snap.settingsVersion) }).jsonObject
                remoteSettings = json
                snap = snap.copy(settings = sealed, settingsVersion = r.getValue("version").jsonPrimitive.long)
                store.save(snap)
                return
            } catch (e: com.vaultspec.mail.net.MailException) {
                if (e.status != 409) throw e
                snap = snap.copy(settingsVersion = api.json("GET", "/v1/settings").jsonObject["version"]?.jsonPrimitive?.long ?: 0)
            }
        }
    }

    private fun settingsJson(sections: JsonElement, rules: JsonElement) = "$sections|$rules"

    companion object {
        private val SPAM_ACTIONS = setOf("reject", "add header", "rewrite subject")
        private fun person(p: VSM.Person) = com.vaultspec.mail.sort.Person(p.name.ifEmpty { p.address }, p.address)
        private fun epoch(iso: String?): Long? = iso?.let {
            runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() ?: runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        }

        /** The message state the web keeps: { read, starred, folder, section }. */
        fun stateOf(m: Message): JsonObject = buildJsonObject {
            put("read", !m.unread); put("starred", m.starred); put("folder", m.folder)
            put("section", m.sectionOverride?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: JsonNull)
        }

        private fun stored(a: VaultSpecAccount) = StoredAccount(a.id, a.username,
            a.addresses.map { StoredAddress(it.id, it.address.lowercase(), it.active, it.main) })

        /** After sign-in or sign-up: open the account's Mail key (made here, the first time), then each address's keys. */
        suspend fun start(signedIn: SignedIn, accounts: AccountClient, device: Device, mailBaseUrl: String): MailSession {
            val mailKey = accounts.productKey(signedIn, "mail")
                ?: VSP.randomBytes(32).also { accounts.setProductKey(signedIn, "mail", it) }
            return MailSession(signedIn.session, stored(signedIn.account), mailKey, accounts, device, mailBaseUrl).apply {
                loadKeys()
                ensureAddressKeys()
                persist()
            }
        }

        /**
         * Opening the app again with the Mail key from biometrics: a fresh session from the stored refresh token, the
         * account's current addresses (one added on the web shows up here), then the keys.
         */
        suspend fun resume(mailKey: ByteArray, accounts: AccountClient, device: Device, mailBaseUrl: String): MailSession {
            val refresh = device.loadRefreshToken() ?: throw SignedOutException()
            val session = try {
                accounts.refresh(AccountSession("", refresh))
            } catch (e: me.vaultspec.account.AccountServerException) {
                if (e.status == 401) throw SignedOutException() else throw e
            } catch (e: me.vaultspec.account.AccountOfflineException) {
                // No network: open what's stored. The empty access token makes the first request renew the session.
                val account = device.loadAccount() ?: throw e
                return MailSession(AccountSession("", refresh), account, mailKey, accounts, device, mailBaseUrl).apply {
                    openKeys(snap.keys ?: throw e)
                    offline = true
                }
            }
            device.saveRefreshToken(session.refreshToken)
            return MailSession(session, stored(accounts.account(session)), mailKey, accounts, device, mailBaseUrl).apply {
                loadKeys()
                ensureAddressKeys()
                persist()
            }
        }
    }
}

/** The stored session no longer works (signed out elsewhere, or the password changed): sign in again. */
class SignedOutException : Exception("You were signed out. Sign in again to open your mail.")

