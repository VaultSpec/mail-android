package com.vaultspec.mail.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeVisitor
import java.io.ByteArrayInputStream
import java.util.Properties
import javax.mail.Multipart
import javax.mail.Part
import javax.mail.Session
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeUtility

/**
 * Reads a decrypted message on the phone, the same way the web's live/mime.ts does: the plain text (or the HTML made
 * into text, with nothing in it run or loaded), split into paragraphs, and the attached files. Nothing here touches
 * the network.
 */
object MimeReader {
    class File(val name: String, val type: String, val data: ByteArray)
    /** [html] is sanitised (see [cleanHtml]); null when the message has no HTML part. */
    class Read(val body: List<String>, val files: List<File>, val html: String? = null)

    fun read(raw: ByteArray): Read {
        val message = MimeMessage(Session.getInstance(Properties()), ByteArrayInputStream(raw))
        var text: String? = null
        var html: String? = null
        val files = mutableListOf<File>()

        fun walk(part: Part) {
            if (part.isMimeType("multipart/*")) {
                val mp = part.content as Multipart
                for (i in 0 until mp.count) walk(mp.getBodyPart(i))
                return
            }
            val disposition = runCatching { part.disposition?.lowercase() }.getOrNull()
            val name = runCatching { part.fileName?.let(MimeUtility::decodeText) }.getOrNull()
            val isText = part.isMimeType("text/plain") || part.isMimeType("text/html")
            if (isText && disposition != Part.ATTACHMENT && name == null) {
                val content = textOf(part)
                if (part.isMimeType("text/plain")) { if (text == null) text = content } else if (html == null) html = content
                return
            }
            // As postal-mime: everything else is a file, except parts shown inside the message (inline images)
            if (disposition == Part.INLINE && !isText) return
            val type = runCatching { part.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")
            files += File(name ?: if (part.isMimeType("message/rfc822")) "message.eml" else "Attachment", type, part.inputStream.use { it.readBytes() })
        }
        walk(message)

        val plain = text?.takeIf { it.isNotBlank() } ?: html?.let(::htmlText) ?: ""
        val body = plain.replace("\r\n", "\n").split(Regex("\\n\\s*\\n"))
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }.filter { it.isNotEmpty() }
        return Read(body.ifEmpty { listOf("(This message has no text.)") }, files, html?.let(::cleanHtml))
    }

    private fun textOf(part: Part): String = try {
        part.content as? String ?: part.inputStream.use { it.readBytes().decodeToString() }
    } catch (e: java.io.UnsupportedEncodingException) {
        part.inputStream.use { it.readBytes().decodeToString() }
    }

    /** HTML to plain text. Jsoup only parses: no scripts run and no images or styles load. */
    fun htmlText(html: String): String {
        val doc = Jsoup.parse(html)
        doc.select("style, script, head, title").remove()
        val out = StringBuilder()
        val blocks = setOf("p", "div", "tr", "li", "h1", "h2", "h3", "h4", "table")
        doc.body().traverse(object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                when {
                    node is TextNode -> out.append(node.wholeText)
                    node is Element && node.normalName() == "br" -> out.append('\n')
                }
            }
            override fun tail(node: Node, depth: Int) {
                if (node is Element && node.normalName() in blocks) out.append("\n\n")
            }
        })
        return out.toString().replace('\u00a0', ' ')
    }

    /**
     * HTML made safe to show: only formatting tags and attributes are kept (no scripts, forms, frames, objects or event
     * handlers), links keep only http, https and mailto. The viewer also runs without JavaScript and, until allowed,
     * without loading anything from the network.
     */
    fun cleanHtml(html: String): String {
        val safelist = org.jsoup.safety.Safelist.relaxed()
            .addTags("style", "center", "font", "hr", "span", "div")
            .addAttributes(":all", "style", "class", "align", "valign", "width", "height", "bgcolor", "color", "dir", "border",
                           "cellpadding", "cellspacing")
            .addAttributes("font", "face", "size")
            .removeProtocols("img", "src", "http", "https").addProtocols("img", "src", "http", "https", "data", "cid")
            .addProtocols("a", "href", "mailto")
        val dirty = Jsoup.parse(html)
        // Styles in <head> would be dropped with it: move them into the body first
        dirty.head().select("style").forEach { dirty.body().prependChild(it.clone()) }
        return org.jsoup.safety.Cleaner(safelist).clean(dirty).apply { outputSettings().prettyPrint(false) }.body().html()
    }

    /** The same sizes the web shows. */
    fun size(n: Int): String = when {
        n < 1024 -> "$n B"
        n < 1024 * 1024 -> "${Math.round(n / 1024.0)} KB"
        else -> "%.1f MB".format(java.util.Locale.UK, n / 1024.0 / 1024.0)
    }
}
