package com.vaultspec.mail

import com.vaultspec.mail.ui.isDesigned
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A plain note reads in the reader's own colours; mail its sender laid out keeps its light page. */
class HtmlLookTest {
    @Test fun plainNotesUseTheReadersColours() {
        assertFalse(isDesigned("""<div dir="ltr">Test</div>"""))
        assertFalse(isDesigned("""<div dir="ltr">Hi,<br><b>See you</b> at 5. <a href="https://example.com">Map</a></div>"""))
        assertFalse(isDesigned("""<p>The background check came back fine, and the colour is blue.</p>"""))
    }

    @Test fun laidOutMailKeepsItsPage() {
        assertTrue(isDesigned("""<table width="600"><tr><td>Your receipt</td></tr></table>"""))
        assertTrue(isDesigned("""<div style="background-color:#000">Sale</div>"""))
        assertTrue(isDesigned("""<p style="font-size:14px; color:#333">Newsletter</p>"""))
        assertTrue(isDesigned("""<img src="data:image/png;base64,AAAA">"""))
        assertTrue(isDesigned("""<body bgcolor="#ffffff">Hello</body>"""))
        assertTrue(isDesigned("""<font color="red">Hello</font>"""))
    }
}
