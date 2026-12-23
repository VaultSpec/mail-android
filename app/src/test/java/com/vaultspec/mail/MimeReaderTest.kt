package com.vaultspec.mail

import com.vaultspec.mail.data.MimeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MimeReaderTest {
    private fun crlf(s: String) = s.trimIndent().replace("\n", "\r\n").toByteArray()

    @Test fun readsTextHtmlAndFiles() {
        val raw = crlf("""
            From: Asha <asha@example.com>
            To: me@vaultspecmail.com
            Subject: Trip
            MIME-Version: 1.0
            Content-Type: multipart/mixed; boundary="outer"

            --outer
            Content-Type: multipart/alternative; boundary="alt"

            --alt
            Content-Type: text/plain; charset=utf-8

            Hello there,
            here is the plan.

            See you   soon.
            --alt
            Content-Type: text/html; charset=utf-8

            <p>Hello there,</p><script>alert(1)</script><p onclick="x()">See you <a href="javascript:evil()">soon</a> <a href="https://example.com">site</a></p>
            --alt--
            --outer
            Content-Type: application/pdf; name="ticket.pdf"
            Content-Disposition: attachment; filename="ticket.pdf"
            Content-Transfer-Encoding: base64

            JVBERi0xLjQK
            --outer--
        """)
        val r = MimeReader.read(raw)
        assertEquals(listOf("Hello there, here is the plan.", "See you soon."), r.body.map { it.replace("\n", " ") })
        assertEquals(1, r.files.size)
        assertEquals("ticket.pdf", r.files[0].name)
        assertEquals("application/pdf", r.files[0].type)
        assertEquals("%PDF-1.4\n", r.files[0].data.decodeToString())
        val html = assertNotNullAndGet(r.html)
        assertFalse(html.contains("script", ignoreCase = true))
        assertFalse(html.contains("onclick", ignoreCase = true))
        assertFalse(html.contains("javascript:", ignoreCase = true))
        assertTrue(html.contains("https://example.com"))
    }

    @Test fun htmlOnlyBecomesParagraphs() {
        val raw = crlf("""
            From: shop@example.com
            Subject: Order
            MIME-Version: 1.0
            Content-Type: text/html; charset=utf-8

            <html><head><style>p{color:red}</style><title>x</title></head><body><div>Order 42 shipped</div><p>Thanks<br>Team</p></body></html>
        """)
        val r = MimeReader.read(raw)
        assertEquals(listOf("Order 42 shipped", "Thanks\nTeam"), r.body)
        assertTrue("head styles kept for the viewer", assertNotNullAndGet(r.html).contains("color:red"))
        assertTrue(r.files.isEmpty())
    }

    @Test fun emptyMessageSaysSo() {
        val r = MimeReader.read(crlf("""
            From: a@example.com
            Subject: Empty
            Content-Type: text/plain

        """))
        assertEquals(listOf("(This message has no text.)"), r.body)
    }

    @Test fun sizesMatchTheWeb() {
        assertEquals("900 B", MimeReader.size(900))
        assertEquals("2 KB", MimeReader.size(2048))
        assertEquals("1.5 MB", MimeReader.size(1572864))
    }

    private fun assertNotNullAndGet(s: String?): String { assertNotNull(s); return s!! }
}
