package com.vaultspec.mail.data

import android.content.Context
import com.vaultspec.mail.sort.Person
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Sortable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a message lives. Sections only apply in the inbox. */
enum class Folder(val id: String, val label: String) {
    INBOX("inbox", "Inbox"), DRAFTS("drafts", "Drafts"), SENT("sent", "Sent"), ARCHIVE("archive", "Archive"),
    SPAM("spam", "Spam"), TRASH("trash", "Trash");

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: INBOX }
}

/** [index] finds the decrypted bytes of a live message's file (held in memory only, see MailSession.files). */
/** Something being written: a new message, a reply, a forward or a saved draft opened again. [id] is set once it's a draft. */
data class Draft(
    val id: String? = null,
    val from: String = "",
    val to: List<Person> = emptyList(),
    val cc: List<Person> = emptyList(),
    val subject: String = "",
    val text: String = "",
    val inReplyTo: String? = null,
    val references: List<String> = emptyList(),
    val files: List<com.vaultspec.mail.crypto.VSM.OutFile> = emptyList(),
)

@Serializable data class Attachment(val name: String, val size: String, val type: String = "", val index: Int = -1)

/** A decrypted message as the app shows it. The same shape as the web app's Message (web/src/sorter.ts). */
@Serializable
data class Message(
    val id: String,
    val from: Person,
    val to: List<Person> = emptyList(),
    val subject: String,
    val body: List<String> = emptyList(),
    /** Label and value rows of a receipt. */
    val receipt: List<List<String>> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    /** Epoch milliseconds. */
    val date: Long = 0,
    val unread: Boolean = false,
    val starred: Boolean = false,
    val folder: String = "inbox",
    /** Sent between VaultSpec addresses: end-to-end encrypted. Otherwise encrypted on arrival. */
    val e2e: Boolean = false,
    val listUnsubscribe: Boolean = false,
    /** Set when you move one message without making a rule. */
    val sectionOverride: String? = null,
    /** inbox, sent or draft: how the Mail server stored it. */
    val kind: String = "inbox",
    /** Sender checks made when it arrived, and delivery-failure details. */
    val auth: com.vaultspec.mail.crypto.VSM.Auth? = null,
    val bounce: com.vaultspec.mail.crypto.VSM.Bounce? = null,
    /** Threading headers, for replies (phase 4). */
    val messageId: String? = null,
    val inReplyTo: String? = null,
    val references: List<String> = emptyList(),
    /** Came from the Mail server (not sample data); [bodyLoaded] once the whole message was decrypted here. */
    val remote: Boolean = false,
    val bodyLoaded: Boolean = false,
    /** The message's HTML, sanitised, in memory only while it's open (shown in the locked-down viewer). */
    @kotlinx.serialization.Transient val html: String? = null,
    val cc: List<Person> = emptyList(),
) {
    val sortable get() = Sortable(from, subject, listUnsubscribe, sectionOverride)
    val preview get() = body.joinToString(" ").replace(Regex("\\s+"), " ").trim()
}

/** The sample inbox, the same people and messages as the web app's "look around" mode (assets/sample-mail.json). */
object SampleMail {
    @Serializable
    private data class Raw(
        val id: String, val from: Person, val to: List<Person> = emptyList(), val subject: String, val body: List<String> = emptyList(),
        val receipt: List<List<String>> = emptyList(), val attachments: List<Attachment> = emptyList(), val minutesAgo: Long,
        val unread: Boolean = false, val starred: Boolean = false, val folder: String = "inbox", val e2e: Boolean = false,
        val listUnsubscribe: Boolean = false,
    )

    @Serializable
    private data class File(val me: Person, val contacts: List<String>, val rules: List<Rule>, val messages: List<Raw>)

    class Inbox(val me: Person, val contacts: List<String>, val rules: List<Rule>, val messages: List<Message>)

    fun load(context: Context, now: Long = System.currentTimeMillis()): Inbox {
        val text = context.assets.open("sample-mail.json").use { it.readBytes().decodeToString() }
        val f = Json { ignoreUnknownKeys = true }.decodeFromString(File.serializer(), text)
        return Inbox(f.me, f.contacts, f.rules, f.messages.map { r ->
            Message(r.id, r.from, r.to, r.subject, r.body, r.receipt, r.attachments, now - r.minutesAgo * 60_000, r.unread, r.starred,
                    r.folder, r.e2e, r.listUnsubscribe)
        })
    }
}
