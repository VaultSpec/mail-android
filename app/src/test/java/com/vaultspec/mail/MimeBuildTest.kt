package com.vaultspec.mail

import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.crypto.VSP
import com.vaultspec.mail.data.MimeReader
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The phone builds the same bytes as the web (mime-vector.json comes from web/src/crypto/vsm.ts buildMime). */
class MimeBuildTest {
    private val vector = Json.parseToJsonElement(javaClass.getResource("/mime-vector.json")!!.readText()).jsonObject

    private fun base(files: List<VSM.OutFile> = emptyList()) = VSM.Outgoing(
        from = VSM.Person("Asha Rao", "asha@vaultspecmail.com"),
        to = listOf(VSM.Person("Ravi", "ravi@vaultspec.me"), VSM.Person("", "friend@example.com")),
        cc = listOf(VSM.Person("Zoë \"Z\" Müller", "zoe@example.org")),
        subject = "Trip plans — Goa ✈", text = "Hi Ravi,\n\nTickets attached.\nSee you soon.", date = Instant.parse("2026-12-23T08:09:10Z"),
        messageId = "<11111111-2222-3333-4444-555555555555@vaultspecmail.com>", inReplyTo = "<a@x>", references = listOf("<z@x>", "<a@x>"),
        attachments = files, boundary = "vsm-fixed",
    )

    @Test fun plainMatchesTheWeb() {
        assertEquals(vector.getValue("plain").jsonPrimitive.content, VSM.buildMime(base()).decodeToString())
    }

    @Test fun attachmentsMatchTheWeb() {
        val files = listOf(VSM.OutFile("tickét.pdf", "application/pdf", ByteArray(100) { it.toByte() }), VSM.OutFile("a\"b.txt", "bad type", "hello".toByteArray()))
        assertEquals(vector.getValue("withFile").jsonPrimitive.content, VSM.buildMime(base(files)).decodeToString())
    }

    @Test fun readsBackWhatItBuilt() {
        val read = MimeReader.read(VSM.buildMime(base(listOf(VSM.OutFile("notes.txt", "text/plain", "hello".toByteArray())))))
        assertEquals(listOf("Hi Ravi,", "Tickets attached.\nSee you soon."), read.body)
        assertEquals("notes.txt", read.files.single().name)
    }

    @Test fun sealedCopyOpensWithTheRecipientsKey() {
        val keys = VSP.PrivateKeys.generate()
        val m = base()
        val raw = VSM.buildMime(m)
        val c = VSM.sealCopy(raw, VSM.outgoingSummary(m, raw, listOf("ravi@vaultspec.me")), listOf("11111111-1111-4111-8111-111111111111" to keys.publicKeys().xwing), "inbox")
        val key = VSM.unwrapMessageKey(keys.xwing, c.wrappedKeys.single(), c.id)
        assertTrue(VSM.decryptBody(key, VSP.unb64(c.body), c.id).contentEquals(raw))
        assertEquals("Trip plans — Goa ✈", VSM.decryptSummary(key, c.summary, c.id).subject)
    }
}
