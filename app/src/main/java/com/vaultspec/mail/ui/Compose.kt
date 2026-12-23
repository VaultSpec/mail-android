package com.vaultspec.mail.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vaultspec.mail.crypto.VSM
import com.vaultspec.mail.data.Draft
import com.vaultspec.mail.data.MimeReader
import com.vaultspec.mail.sort.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Attachments are encrypted with the message; this keeps one message (and its copies) a sensible size. The same as the web. */
private const val MAX_FILES_BYTES = 10 * 1024 * 1024
private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val VAULTSPEC_ADDRESS = Regex("@(vaultspecmail\\.com|vaultspec\\.me)$", RegexOption.IGNORE_CASE)
private fun vaultSpec(email: String) = VAULTSPEC_ADDRESS.containsMatchIn(email.trim())

/**
 * Writing a message: the same fields and wording as the web's composer. [onSend] returns true once it's sent (the screen
 * closes) and false if it wasn't (the screen stays, with what was written). [onClose] gets the draft when there's
 * something worth keeping, or null; [onDiscard] closes without saving.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    initial: Draft, title: String, addresses: List<String>,
    onSend: suspend (Draft) -> Boolean, onClose: (Draft?) -> Unit, onDiscard: () -> Unit,
) {
    val p = Palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(initial.from.ifEmpty { addresses.firstOrNull().orEmpty() }) }
    val to = remember { mutableStateListOf<Person>().apply { addAll(initial.to) } }
    val cc = remember { mutableStateListOf<Person>().apply { addAll(initial.cc) } }
    var typingTo by remember { mutableStateOf("") }
    var typingCc by remember { mutableStateOf("") }
    var showCc by remember { mutableStateOf(initial.cc.isNotEmpty()) }
    var subject by remember { mutableStateOf(initial.subject) }
    var body by remember { mutableStateOf(initial.text) }
    val files = remember { mutableStateListOf<VSM.OutFile>().apply { addAll(initial.files) } }
    var bad by remember { mutableStateOf<String?>(null) }
    var tooBig by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    // Typed addresses count once they look whole, like the web: on a comma, space or semicolon, or when the field is left
    fun add(raw: String, into: MutableList<Person>): String {
        val parts = raw.split(Regex("[,\\s;]+")).filter { it.isNotBlank() }
        val ok = parts.filter { EMAIL.matches(it) }
        val wrong = parts.filterNot { EMAIL.matches(it) }
        bad = wrong.firstOrNull()
        for (e in ok) if (into.none { it.email.equals(e, ignoreCase = true) }) into += Person(e.substringBefore('@'), e)
        return wrong.joinToString(" ")
    }
    fun withTyped(list: List<Person>, typed: String) =
        if (EMAIL.matches(typed.trim()) && list.none { it.email.equals(typed.trim(), true) }) list + Person(typed.trim().substringBefore('@'), typed.trim()) else list
    fun current() = Draft(initial.id, from, withTyped(to, typingTo), withTyped(cc, typingCc), subject, body,
                          initial.inReplyTo, initial.references, files.toList())
    fun worthKeeping() = to.isNotEmpty() || cc.isNotEmpty() || typingTo.isNotBlank() || subject.isNotBlank() || body.isNotBlank() || files.isNotEmpty()
    fun close() = onClose(if (worthKeeping()) current() else null)

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val r = context.contentResolver
                        val name = r.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "attachment"
                        val data = r.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
                        VSM.OutFile(name, r.getType(uri) ?: "application/octet-stream", data)
                    }.getOrNull()
                }
            }
            val next = files + picked.filter { f -> files.none { it.name == f.name && it.data.size == f.data.size } }
            tooBig = next.sumOf { it.data.size } > MAX_FILES_BYTES
            if (!tooBig) { files.clear(); files.addAll(next) }
        }
    }

    BackHandler(!sending) { close() }

    val all = withTyped(to, typingTo) + withTyped(cc, typingCc)
    val outside = all.filterNot { vaultSpec(it.email) }

    Box(Modifier.fillMaxSize().background(p.background).statusBarsPadding().navigationBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ close() }, enabled = !sending, modifier = Modifier.semantics { contentDescription = "Save draft and close" }) {
                    Icon(Lucide.ArrowLeft, null, tint = p.text)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton({ pick.launch(arrayOf("*/*")) }, enabled = !sending, modifier = Modifier.semantics { contentDescription = "Attach files" }) {
                    Icon(Lucide.Paperclip, null, Modifier.size(20.dp), tint = p.muted)
                }
                IconButton(onDiscard, enabled = !sending, modifier = Modifier.semantics { contentDescription = "Discard" }) {
                    Icon(Lucide.Trash2, null, Modifier.size(20.dp), tint = p.muted)
                }
                Spacer(Modifier.width(Space.xs))
                if (sending) Row(Modifier.heightIn(min = 44.dp).padding(horizontal = Space.lg), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = p.accentText, strokeWidth = 2.dp)
                    Spacer(Modifier.width(Space.sm))
                    Text("Sending", style = MaterialTheme.typography.labelLarge, color = p.muted)
                } else PrimaryButton("Send", Lucide.Send, {
                    typingTo = add(typingTo, to); typingCc = add(typingCc, cc)
                    if (to.isEmpty() && cc.isEmpty()) { bad = bad ?: ""; return@PrimaryButton }
                    sending = true
                    scope.launch { val d = current(); if (!onSend(d)) sending = false }
                }, enabled = all.isNotEmpty() || typingTo.isNotBlank())
            }
            HairLine()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (addresses.size > 1) FromRow(from, addresses) { from = it } else FieldRow("From") {
                    Text(from, style = MaterialTheme.typography.bodyLarge, color = p.body)
                }
                HairLine()
                RecipientRow("To", to, typingTo, { typingTo = it; if (Regex("[,;\\s]").containsMatchIn(it)) typingTo = add(it, to) },
                             onLeave = { typingTo = add(typingTo, to) }, autofocus = initial.to.isEmpty(),
                             trailing = if (!showCc) ({ TextAction("Cc") { showCc = true } }) else null)
                HairLine()
                if (showCc) {
                    RecipientRow("Cc", cc, typingCc, { typingCc = it; if (Regex("[,;\\s]").containsMatchIn(it)) typingCc = add(it, cc) },
                                 onLeave = { typingCc = add(typingCc, cc) }, autofocus = false)
                    HairLine()
                }
                if (bad != null && bad!!.isNotEmpty()) Text("“$bad” isn't an email address.", style = MaterialTheme.typography.bodySmall, color = p.danger,
                    modifier = Modifier.padding(horizontal = Space.xl, vertical = Space.sm).semantics { error("Check the address") })
                else if (bad == "") Text("Add someone to send to.", style = MaterialTheme.typography.bodySmall, color = p.danger,
                    modifier = Modifier.padding(horizontal = Space.xl, vertical = Space.sm))
                FieldRow("Subject") {
                    Field(subject, { subject = it }, "Subject", "", capitalization = KeyboardCapitalization.Sentences)
                }
                HairLine()
                val bodyFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (initial.to.isNotEmpty()) runCatching { bodyFocus.requestFocus() } }
                Box(Modifier.fillMaxWidth().heightIn(min = 240.dp).padding(horizontal = Space.xl, vertical = Space.lg)) {
                    val style = MaterialTheme.typography.bodyLarge.copy(color = p.text)
                    if (body.isEmpty()) Text("Write your message", style = style.copy(color = p.faint))
                    BasicTextField(body, { body = it }, textStyle = style, cursorBrush = SolidColor(p.accentText),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).focusRequester(bodyFocus).semantics { contentDescription = "Message" })
                }
                if (files.isNotEmpty() || tooBig) {
                    FlowRow(Modifier.padding(horizontal = Space.xl).padding(bottom = Space.lg),
                            horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        for (f in files) FileChip(f) { files.remove(f); tooBig = false }
                    }
                    if (tooBig) Text("Attachments can add up to 10 MB.", style = MaterialTheme.typography.bodySmall, color = p.danger,
                                     modifier = Modifier.padding(horizontal = Space.xl).padding(bottom = Space.lg))
                }
            }
            HairLine()
            // What happens to it, said plainly before it's sent (the web's wording)
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.md), verticalAlignment = Alignment.CenterVertically) {
                val e2e = all.isNotEmpty() && outside.isEmpty()
                if (e2e) { Icon(Lucide.Lock, null, Modifier.size(13.dp), tint = p.success); Spacer(Modifier.width(6.dp)) }
                Text(when {
                    all.isEmpty() -> "Mail to VaultSpec addresses is end-to-end encrypted."
                    e2e -> "End-to-end encrypted with post-quantum keys"
                    outside.size == all.size -> "Outside VaultSpec, so it's sent over TLS."
                    else -> "${outside.joinToString(", ") { it.email }} ${if (outside.size > 1) "are" else "is"} outside VaultSpec, so it's sent over TLS."
                }, style = MaterialTheme.typography.bodySmall, fontWeight = if (e2e) FontWeight.Medium else FontWeight.Normal,
                   color = if (e2e) p.success else p.muted)
            }
        }
    }
}

@Composable
private fun HairLine() = Box(Modifier.fillMaxWidth().heightIn(min = 1.dp, max = 1.dp).background(Palette.outline))

@Composable
private fun FieldRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.muted, modifier = Modifier.width(64.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun TextAction(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clip(Pill).clickable(role = Role.Button, onClickLabel = "Add $label", onClick = onClick).padding(horizontal = Space.md),
        contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Palette.accentText)
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, placeholder: String,
                  type: KeyboardType = KeyboardType.Text, capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
                  modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val p = Palette
    Box(modifier.padding(vertical = 14.dp)) {
        val style = MaterialTheme.typography.bodyLarge.copy(color = p.text)
        if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style.copy(color = p.faint))
        BasicTextField(value, onChange, singleLine = true, textStyle = style, cursorBrush = SolidColor(p.accentText),
            keyboardOptions = KeyboardOptions(capitalization = capitalization, autoCorrectEnabled = type != KeyboardType.Email, keyboardType = type, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone?.invoke(); defaultKeyboardAction(ImeAction.Next) }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label })
    }
}

/** Addresses as chips (green lock for VaultSpec ones: end-to-end), then the field for the next one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipientRow(label: String, list: MutableList<Person>, typing: String, onTyping: (String) -> Unit, onLeave: () -> Unit,
                         autofocus: Boolean, trailing: (@Composable () -> Unit)? = null) {
    val p = Palette
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autofocus) runCatching { focus.requestFocus() } }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = Space.xl, end = Space.sm), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.muted, modifier = Modifier.width(64.dp).padding(top = 15.dp))
        FlowRow(Modifier.weight(1f).padding(vertical = Space.sm), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (person in list.toList()) {
                val e2e = vaultSpec(person.email)
                Row(Modifier.widthIn(max = 232.dp).heightIn(min = 32.dp).clip(Pill).background(if (e2e) p.success.copy(alpha = 0.12f) else p.raised)
                        .border(1.dp, if (e2e) p.success.copy(alpha = 0.35f) else p.outline, Pill).padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (e2e) { Icon(Lucide.Lock, null, Modifier.size(12.dp), tint = p.success); Spacer(Modifier.width(4.dp)) }
                    Text(person.email, style = MaterialTheme.typography.bodySmall, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                         modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = if (e2e) "${person.email}, VaultSpec address: end-to-end encrypted" else "${person.email}, outside VaultSpec: sent over TLS" })
                    Box(Modifier.size(32.dp).clip(Pill).clickable(role = Role.Button, onClickLabel = "Remove ${person.email}") { list.remove(person) },
                        contentAlignment = Alignment.Center) {
                        Icon(Lucide.X, "Remove ${person.email}", Modifier.size(13.dp), tint = p.muted)
                    }
                }
            }
            var had by remember { mutableStateOf(false) }
            Box(Modifier.widthIn(min = 96.dp).weight(1f, fill = true).focusRequester(focus).onFocusChanged {
                if (had && !it.isFocused) onLeave(); had = it.isFocused
            }) {
                Field(typing, onTyping, "$label addresses", if (list.isEmpty()) "name@vaultspecmail.com" else "", type = KeyboardType.Email, onDone = onLeave)
            }
        }
        if (trailing != null) Box(Modifier.padding(top = 4.dp)) { trailing() }
    }
}

@Composable
private fun FromRow(from: String, addresses: List<String>, onPick: (String) -> Unit) {
    val p = Palette
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.DropdownList) { open = true }
                .semantics { contentDescription = "From $from" }.padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
            Text("From", style = MaterialTheme.typography.bodyMedium, color = p.muted, modifier = Modifier.width(64.dp))
            Text(from, style = MaterialTheme.typography.bodyLarge, color = p.text, modifier = Modifier.weight(1f))
            Icon(Lucide.ChevronDown, null, Modifier.size(16.dp), tint = p.muted)
        }
        DropdownMenu(open, { open = false }, containerColor = p.raised) {
            for (a in addresses) DropdownMenuItem(text = { Text(a) }, onClick = { onPick(a); open = false },
                trailingIcon = if (a == from) ({ Icon(Lucide.Check, null, Modifier.size(16.dp), tint = p.accentText) }) else null)
        }
    }
}

@Composable
private fun FileChip(f: VSM.OutFile, onRemove: () -> Unit) {
    val p = Palette
    Row(Modifier.heightIn(min = 40.dp).clip(Pill).background(p.raised).border(1.dp, p.outline, Pill).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.Paperclip, null, Modifier.size(14.dp), tint = p.muted)
        Spacer(Modifier.width(6.dp))
        Text(f.name, style = MaterialTheme.typography.bodySmall, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
             modifier = Modifier.widthIn(max = 200.dp))
        Spacer(Modifier.width(6.dp))
        Text(MimeReader.size(f.data.size), style = MaterialTheme.typography.bodySmall, color = p.muted)
        Box(Modifier.size(40.dp).clip(Pill).clickable(role = Role.Button, onClickLabel = "Remove ${f.name}", onClick = onRemove), contentAlignment = Alignment.Center) {
            Icon(Lucide.X, "Remove ${f.name}", Modifier.size(13.dp), tint = p.muted)
        }
    }
}

// ─── Starting points, the same as the web's reply ───────────────────────────

object Drafts {
    private fun re(subject: String) = if (Regex("^re:", RegexOption.IGNORE_CASE).containsMatchIn(subject)) subject else "Re: $subject"
    private fun clean(subject: String) = if (subject == "(No subject)") "" else subject

    /** Threading: a reply points at the message, so it joins the same conversation in every mail app. */
    fun reply(m: com.vaultspec.mail.data.Message, mine: List<String>, all: Boolean): Draft {
        val sent = m.folder == "sent"
        val base = if (sent) m.to else listOf(m.from)
        val others = if (all) (m.to + m.cc).filter { p -> mine.none { it.equals(p.email, true) } && base.none { it.email.equals(p.email, true) } } else emptyList()
        return Draft(
            from = (if (sent) m.from.email else mine.firstOrNull { a -> (m.to + m.cc).any { it.email.equals(a, true) } }) ?: "",
            to = if (sent || !all) base else base + others.filter { p -> m.to.any { it.email.equals(p.email, true) } },
            cc = if (all) others.filter { p -> m.cc.any { it.email.equals(p.email, true) } } else emptyList(),
            subject = if (sent) clean(m.subject) else re(clean(m.subject)),
            inReplyTo = if (sent) null else m.messageId,
            references = if (sent || m.messageId == null) emptyList() else m.references + m.messageId,
        )
    }

    fun forward(m: com.vaultspec.mail.data.Message, files: List<VSM.OutFile>, mine: List<String>): Draft {
        val subject = clean(m.subject)
        val header = buildString {
            append("\n\n---------- Forwarded message ----------\n")
            append("From: ${m.from.name.takeIf { it.isNotEmpty() && it != m.from.email }?.let { "$it <${m.from.email}>" } ?: m.from.email}\n")
            append("Date: ${java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.LONG, java.text.DateFormat.SHORT).format(java.util.Date(m.date))}\n")
            append("Subject: $subject\n")
            if (m.to.isNotEmpty()) append("To: ${m.to.joinToString(", ") { it.email }}\n")
            append("\n")
        }
        return Draft(
            from = mine.firstOrNull { a -> (m.to + m.cc).any { it.email.equals(a, true) } } ?: "",
            subject = if (Regex("^fwd?:", RegexOption.IGNORE_CASE).containsMatchIn(subject)) subject else "Fwd: $subject",
            text = header + m.body.joinToString("\n\n"), files = files,
        )
    }

    fun edit(m: com.vaultspec.mail.data.Message, files: List<VSM.OutFile>) = Draft(
        id = m.id, from = m.from.email, to = m.to, cc = m.cc, subject = clean(m.subject), text = m.body.joinToString("\n\n"),
        inReplyTo = m.inReplyTo, references = m.references, files = files,
    )
}
