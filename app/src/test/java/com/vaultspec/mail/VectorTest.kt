package com.vaultspec.mail

import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.crypto.VSP
import com.vaultspec.mail.sort.Person
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Section
import com.vaultspec.mail.sort.Sortable
import com.vaultspec.mail.sort.Sorter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

/**
 * Checks the Kotlin ports against vectors made by the web app's own code (vaultspec-mail web/scripts/vectors.ts),
 * so a message sealed on the web opens here and a section on the phone is the same as on the web.
 */
class VectorTest {
    private val spec = File(System.getProperty("user.dir")).resolve("../spec").canonicalFile
    private val json = Json { ignoreUnknownKeys = true }
    private fun load(name: String) = json.parseToJsonElement(spec.resolve(name).readText()).jsonObject
    private fun JsonElement.str() = jsonPrimitive.content
    private fun JsonObject.hex(key: String) = VSP.unhex(getValue(key).str())
    private fun envelope(e: JsonElement) = json.decodeFromJsonElement(VSP.Envelope.serializer(), e)

    private val vsm by lazy { load("vsm-vectors.json") }

    @Test fun xwingOfficialVectors() {
        for (v in load("xwing-vectors.json").getValue("vectors").jsonArray.map { it.jsonObject }) {
            assertEquals(v.getValue("pk").str(), VSP.hex(VSP.xwingPublicKey(v.hex("seed"))))
            assertEquals(v.getValue("ss").str(), VSP.hex(VSP.xwingDecapsulate(v.hex("seed"), v.hex("ct"))))
        }
    }

    @Test fun aadStringsMatchTheWeb() {
        val aad = vsm.getValue("aad").jsonObject
        val (id, key, user) = listOf("messageId", "keyId", "userId").map { vsm.getValue(it).str() }
        assertEquals(aad.getValue("messageKey").str(), VSM.AAD.messageKey(id, key))
        assertEquals(aad.getValue("body").str(), VSM.AAD.body(id))
        assertEquals(aad.getValue("summary").str(), VSM.AAD.summary(id))
        assertEquals(aad.getValue("state").str(), VSM.AAD.state(id))
        assertEquals(aad.getValue("addressPrivateKeys").str(), VSM.AAD.addressPrivateKeys("asha@vaultspecmail.com"))
        assertEquals(aad.getValue("settings").str(), VSM.AAD.settings(user))
    }

    @Test fun addressKeyProofMessage() {
        val a = vsm.getValue("addressKey").jsonObject
        val pk = a.getValue("publicKeys").jsonObject
        val keys = VSP.PublicKeys(pk.hex("xwing"), pk.hex("ed25519"), pk.hex("mldsa65"))
        assertEquals(a.getValue("message").str(), VSP.hex(VSM.addressKeyMessage(a.getValue("address").str(), keys)))
    }

    @Test fun opensAMessageSealedOnTheWeb() {
        val id = vsm.getValue("messageId").str()
        val wrapped = json.decodeFromJsonElement(VSM.WrappedMessageKey.serializer(), vsm.getValue("wrapped"))
        val messageKey = VSM.unwrapMessageKey(vsm.hex("xwingSeed"), wrapped, id)
        assertArrayEquals(vsm.hex("messageKey"), messageKey)

        val s = vsm.getValue("summary").jsonObject
        val summary = VSM.decryptSummary(messageKey, envelope(s.getValue("envelope")), id)
        assertEquals(json.decodeFromJsonElement(VSM.Summary.serializer(), s.getValue("plaintext")), summary)
        assertEquals("Dinner on Saturday? 🍲", summary.subject)

        val b = vsm.getValue("body").jsonObject
        assertArrayEquals(b.hex("plaintext"), VSM.decryptBody(messageKey, VSP.unb64(b.getValue("blob").str()), id))

        val st = vsm.getValue("state").jsonObject
        assertEquals(st.getValue("plaintext"), VSM.decryptState(messageKey, envelope(st.getValue("envelope")), id))

        val set = vsm.getValue("settings").jsonObject
        val settings = VSM.decryptSettings(set.hex("key"), envelope(set.getValue("envelope")), vsm.getValue("userId").str())
        assertEquals(set.getValue("plaintext"), settings)
        val sections = json.decodeFromJsonElement(ListSerializer(Section.serializer()), settings.jsonObject.getValue("sections"))
        assertEquals(Sorter.DEFAULT_SECTIONS, sections)
    }

    @Test fun wrongKeysAndOtherMessagesDontOpen() {
        val id = vsm.getValue("messageId").str()
        val wrapped = json.decodeFromJsonElement(VSM.WrappedMessageKey.serializer(), vsm.getValue("wrapped"))
        assertThrows(VSP.DecryptionException::class.java) { VSM.unwrapMessageKey(VSP.randomBytes(32), wrapped, id) }
        assertThrows(VSP.DecryptionException::class.java) { VSM.unwrapMessageKey(vsm.hex("xwingSeed"), wrapped, "another-id") }
        val blob = VSP.unb64(vsm.getValue("body").jsonObject.getValue("blob").str())
        assertThrows(VSP.DecryptionException::class.java) { VSM.decryptBody(vsm.hex("messageKey"), blob, "another-id") }
    }

    @Test fun roundTripsWhatThisAppSeals() {
        val seed = VSP.randomBytes(32)
        val messageKey = VSP.randomBytes(32)
        val wrapped = VSM.wrapMessageKey(VSP.xwingPublicKey(seed), messageKey, "m-1", "k-1")
        assertArrayEquals(messageKey, VSM.unwrapMessageKey(seed, wrapped, "m-1"))
        val raw = "Subject: hi\r\n\r\nhello".toByteArray()
        assertArrayEquals(raw, VSM.decryptBody(messageKey, VSM.encryptBody(messageKey, raw, "m-1"), "m-1"))
        val summary = VSM.Summary(from = VSM.Person("A", "a@vaultspec.me"), subject = "hi", preview = "hello")
        assertEquals(summary, VSM.decryptSummary(messageKey, VSM.encryptSummary(messageKey, summary, "m-1"), "m-1"))
    }

    // ─── Sorting ─────────────────────────────────────────────────────────────

    private val sorter by lazy { load("sorter-vectors.json") }

    @Test fun sortsLikeTheWeb() {
        val sections = json.decodeFromJsonElement(ListSerializer(Section.serializer()), sorter.getValue("sections"))
        assertEquals(Sorter.DEFAULT_SECTIONS, sections)
        val contacts = sorter.getValue("contacts").jsonArray.map { it.str() }
        val sets = sorter.getValue("ruleSets").jsonObject.mapValues { (_, v) -> json.decodeFromJsonElement(ListSerializer(Rule.serializer()), v) }
        val mail = sorter.getValue("mail").jsonArray.associate { e ->
            val m = e.jsonObject
            val from = json.decodeFromJsonElement(Person.serializer(), m.getValue("from"))
            m.getValue("id").str() to Sortable(from, m.getValue("subject").str(), m.getValue("listUnsubscribe").jsonPrimitive.booleanOrNull == true,
                                               m["sectionOverride"]?.jsonPrimitive?.contentOrNull)
        }
        val cases = sorter.getValue("cases").jsonArray.map { it.jsonObject }
        assertEquals(189, cases.size)
        for (c in cases) {
            val m = mail.getValue(c.getValue("message").str()).let { s -> c["override"]?.let { s.copy(sectionOverride = it.str()) } ?: s }
            val p = Sorter.classify(m, sets.getValue(c.getValue("set").str()), Sorter.DEFAULT_SECTIONS, contacts)
            val label = "${c.getValue("set").str()} / ${m.subject}"
            assertEquals(label, c.getValue("sectionId").str(), p.sectionId)
            assertEquals(label, c.getValue("reason").str(), p.reason)
            assertEquals(label, c["ruleId"]?.str(), p.ruleId)
        }
    }

    @Test fun addRuleReplacesAndGoesFirst() {
        val a = sorter.getValue("addRule").jsonObject
        val rules = { k: String -> json.decodeFromJsonElement(ListSerializer(Rule.serializer()), a.getValue(k)) }
        assertEquals(rules("after"), Sorter.addRule(rules("before"), json.decodeFromJsonElement(Rule.serializer(), a.getValue("add"))))
    }

    @Test fun sectionIconsFallBackForOlderSettings() {
        // Sections saved before icons existed have no "icon"; built-ins get their own, sections you made get a tag
        val old = json.decodeFromString(ListSerializer(Section.serializer()),
            """[{"id":"work","name":"Work","color":"#4f7bff","description":"","builtin":true,"hidden":false},
                {"id":"s-1","name":"Travel","color":"#a3e635","description":"","builtin":false,"hidden":false},
                {"id":"s-2","name":"Kids","color":"#a3e635","icon":"rocket","description":"","builtin":false,"hidden":false}]""")
        assertEquals(listOf("briefcase", "tag", "tag"), old.map(Sorter::iconOf))
        assertEquals(listOf("user", "briefcase", "receipt", "bell", "newspaper", "users"), Sorter.DEFAULT_SECTIONS.map(Sorter::iconOf))
    }

    /** What the web registers for an address (PUT /v1/addresses/:address/key) opens and verifies here, and the other way round. */
    @Test fun addressKeysMadeOnTheWebOpenHere() {
        val a = vsm.getValue("addressKeys").jsonObject
        val mailKey = a.hex("mailKey")
        val address = a.getValue("address").str()
        val opened = VSP.decryptJson(mailKey, envelope(a.getValue("privateKeys")), VSM.AAD.addressPrivateKeys(address))
        assertEquals(a.getValue("plaintext"), opened)
        val priv = VSP.json.decodeFromJsonElement(VSP.PrivateKeys.Serialized.serializer(), opened).keys()
        val pub = VSP.json.decodeFromJsonElement(VSP.PublicKeys.Serialized.serializer(), a.getValue("publicKeys")).keys()
        assertArrayEquals(pub.encoded, priv.publicKeys().encoded)
        val signature = VSP.json.decodeFromJsonElement(VSP.Signature.serializer(), a.getValue("signature"))
        assertEquals(true, VSP.verify(pub, VSM.addressKeyMessage(address, pub), signature))
        assertEquals(false, VSP.verify(pub, VSM.addressKeyMessage("someone@vaultspec.me", pub), signature))
        assertThrows(VSP.DecryptionException::class.java) {
            VSP.decryptJson(mailKey, envelope(a.getValue("privateKeys")), VSM.AAD.addressPrivateKeys("someone@vaultspec.me"))
        }

        // Made here the way MailSession.ensureAddressKeys makes them: the same JSON shape the web reads
        val mine = VSP.PrivateKeys.generate()
        val sealed = VSP.encryptJson(mailKey, VSP.json.encodeToJsonElement(VSP.PrivateKeys.Serialized.serializer(), mine.toJson()).jsonObject,
                                     VSM.AAD.addressPrivateKeys(address))
        val back = VSP.decryptJson(mailKey, sealed, VSM.AAD.addressPrivateKeys(address))
        assertEquals(setOf("v", "xwing", "ed25519", "mldsa65"), back.keys)
        assertArrayEquals(mine.publicKeys().encoded, VSP.json.decodeFromJsonElement(VSP.PrivateKeys.Serialized.serializer(), back).keys().publicKeys().encoded)
    }
}
