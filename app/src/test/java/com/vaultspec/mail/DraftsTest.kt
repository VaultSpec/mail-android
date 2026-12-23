package com.vaultspec.mail

import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.data.Message
import com.vaultspec.mail.sort.Person
import com.vaultspec.mail.ui.Drafts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Replies, reply all and forwards start the same way as on the web. */
class DraftsTest {
    private val me = "me@vaultspecmail.com"
    private val incoming = Message(
        id = "1", from = Person("Ravi", "ravi@vaultspec.me"), subject = "Plans",
        to = listOf(Person("Me", me), Person("Asha", "asha@example.com")), cc = listOf(Person("Zoe", "zoe@example.org")),
        body = listOf("See you there."), messageId = "<b@x>", references = listOf("<a@x>"),
    )

    @Test fun replyGoesToTheSenderAndThreads() {
        val d = Drafts.reply(incoming, listOf(me), all = false)
        assertEquals(listOf("ravi@vaultspec.me"), d.to.map { it.email })
        assertTrue(d.cc.isEmpty())
        assertEquals("Re: Plans", d.subject)
        assertEquals("<b@x>", d.inReplyTo)
        assertEquals(listOf("<a@x>", "<b@x>"), d.references)
        assertEquals(me, d.from)
    }

    @Test fun replyAllKeepsEveryoneButYou() {
        val d = Drafts.reply(incoming, listOf(me), all = true)
        assertEquals(listOf("ravi@vaultspec.me", "asha@example.com"), d.to.map { it.email })
        assertEquals(listOf("zoe@example.org"), d.cc.map { it.email })
    }

    @Test fun replyDoesNotStackRe() {
        assertEquals("RE: Plans", Drafts.reply(incoming.copy(subject = "RE: Plans"), listOf(me), false).subject)
    }

    @Test fun writingAgainFromSentGoesToTheSamePeople() {
        val sent = incoming.copy(folder = "sent", from = Person("Me", me), to = listOf(Person("Ravi", "ravi@vaultspec.me")))
        val d = Drafts.reply(sent, listOf(me), all = false)
        assertEquals(listOf("ravi@vaultspec.me"), d.to.map { it.email })
        assertEquals("Plans", d.subject)
        assertNull(d.inReplyTo)
    }

    @Test fun forwardCarriesTheTextAndFiles() {
        val f = VSM.OutFile("a.pdf", "application/pdf", byteArrayOf(1, 2))
        val d = Drafts.forward(incoming, listOf(f), listOf(me))
        assertEquals("Fwd: Plans", d.subject)
        assertTrue(d.to.isEmpty())
        assertTrue(d.text.contains("From: Ravi <ravi@vaultspec.me>"))
        assertTrue(d.text.endsWith("See you there."))
        assertEquals(listOf(f), d.files)
    }
}
