package com.vaultspec.mail.data

import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.crypto.VSP
import com.vaultspec.mail.net.MailApi
import kotlinx.serialization.json.Json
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
        val list = api.json("GET", "/v1/keys").jsonObject.getValue("keys").jsonArray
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

    /** Locks: the keys leave memory; the session and the biometric copy stay. */
    fun forget() {
        mailKey.fill(0)
        keys.clear()
    }

    companion object {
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

