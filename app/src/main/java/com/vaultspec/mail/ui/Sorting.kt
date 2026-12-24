package com.vaultspec.mail.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Section
import com.vaultspec.mail.sort.Sorter
import java.util.UUID

/** After your rules, the built-in checks, in the web's words. */
private val ALWAYS_ON = listOf(
    "Receipts from payment services, like Razorpay and Stripe" to "transactional",
    "Social networks, like LinkedIn and Instagram" to "social",
    "Orders, payments, bookings and statements" to "transactional",
    "Mailing lists you can unsubscribe from" to "newsletters",
    "Automatic notifications (no-reply, alerts)" to "updates",
    "Everything else from a person" to "primary",
)

private val ICON_LABEL = mapOf(
    "user" to "Person", "briefcase" to "Briefcase", "receipt" to "Receipt", "bell" to "Bell", "newspaper" to "Newspaper", "users" to "People",
    "tag" to "Tag", "plane" to "Plane", "house" to "House", "landmark" to "Bank", "shopping-bag" to "Shopping bag",
    "graduation-cap" to "Graduation cap", "heart-pulse" to "Health", "code" to "Code", "car" to "Car", "gamepad-2" to "Games",
    "utensils" to "Food", "star" to "Star",
)

private val KINDS = listOf("sender" to "Mail from address", "domain" to "Mail from domain", "subject" to "Subject contains")
private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val DOMAIN = Regex("^[^\\s@]+\\.[^\\s@]+$")

/**
 * Sorting: your rules and sections, the same screen as the web's. Edits are saved to the account's settings, sealed
 * on this phone, so every device sorts the same way and the server never learns them.
 */
@Composable
fun SortingScreen(box: MailboxState, tab: Int, onTab: (Int) -> Unit, onMenu: (() -> Unit)?) {
    val p = Palette
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.lg, end = Space.lg, top = Space.sm, bottom = 64.dp)) {
        item {
            Column(Modifier.widthIn(max = 720.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                    if (onMenu != null) IconButton(onMenu, Modifier.offset(x = (-12).dp)) { Icon(Lucide.Menu, "Sections and folders", tint = p.text) }
                    Text("Sorting", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                }
                Text(if (box.live) "VaultSpec Mail sorts your inbox on this phone, after each message is decrypted. Your sections and rules are encrypted and synced to your other devices, so the server never learns them."
                     else "VaultSpec Mail sorts your inbox on the device, after each message is decrypted. In the sample, changes last until Mail closes.",
                     style = MaterialTheme.typography.bodyMedium, color = p.muted)
                Row(Modifier.padding(top = Space.lg, bottom = Space.lg).clip(Pill).background(p.surface).border(1.dp, p.outline, Pill).padding(4.dp)) {
                    for ((i, label) in listOf("Rules", "Sections").withIndex()) {
                        val on = tab == i
                        Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(Pill).background(if (on) p.raised else Color.Transparent)
                                .clickable(role = Role.Tab) { onTab(i) }.semantics { selected = on }, contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) p.text else p.muted)
                        }
                    }
                }
            }
        }
        if (tab == 0) rules(box) else sections(box)
    }
}

// ─── Rules ───────────────────────────────────────────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.rules(box: MailboxState) {
    val mine = box.rules.filter { it.source == "you" }
    val builtIn = box.rules.filter { it.source == "default" }
    item { GroupHeading("Your rules", "Checked first, top to bottom") }
    if (mine.isEmpty()) item {
        Text("No rules yet. Move a message to another section and tick \"Always for this sender\", or add one below.",
             style = MaterialTheme.typography.bodySmall, color = Palette.muted, modifier = Modifier.padding(bottom = Space.md))
    }
    items(mine, key = { it.id }) { r -> RuleCard(box, r, first = r == mine.first(), last = r == mine.last()) }
    item { AddRule(box) }
    if (builtIn.isNotEmpty()) item { GroupHeading("Built in", "Starter rules you can change or turn off") }
    items(builtIn, key = { it.id }) { r -> RuleCard(box, r, first = r == builtIn.first(), last = r == builtIn.last()) }
    item {
        GroupHeading("Then by what the message is", "After your rules, VaultSpec Mail sorts with these checks")
        Card {
            for ((i, line) in ALWAYS_ON.withIndex()) {
                val s = box.section(line.second)
                Row(Modifier.fillMaxWidth().padding(vertical = Space.sm).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(line.first, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Palette.body)
                    Spacer(Modifier.width(Space.sm))
                    if (s != null) SectionChip(s)
                }
                if (i < ALWAYS_ON.lastIndex) Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).heightIn(min = 1.dp).background(Palette.outline))
            }
        }
        Note(Lucide.Info, "Spam is checked by the server when mail arrives, before it's encrypted, using the sender's SPF, DKIM and DMARC results and a spam score. Sections never leave your devices.")
    }
}

@Composable
private fun RuleCard(box: MailboxState, r: Rule, first: Boolean, last: Boolean) {
    val p = Palette
    val text = Sorter.ruleText(r)
    Card(Modifier.padding(bottom = Space.sm), bottom = Space.xs) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f).alpha(if (r.enabled) 1f else 0.55f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(Space.sm))
            Switch(r.enabled, { on -> box.updateRule(r.id) { it.copy(enabled = on) } },
                   Modifier.semantics { contentDescription = "Rule on: $text" }, colors = switchColors())
        }
        Row(Modifier.padding(top = Space.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.ArrowRight, null, Modifier.size(15.dp), tint = p.faint)
            Spacer(Modifier.width(Space.sm))
            SectionPicker(box, r.sectionId, "Goes to section") { id -> box.updateRule(r.id) { it.copy(sectionId = id) } }
            Spacer(Modifier.weight(1f))
            SmallIcon(Lucide.ArrowUp, "Move up: $text", enabled = !first) { box.reorderRule(r.id, -1) }
            SmallIcon(Lucide.ArrowDown, "Move down: $text", enabled = !last) { box.reorderRule(r.id, 1) }
            Box(Modifier.offset(x = 12.dp)) { SmallIcon(Lucide.Trash2, "Delete rule: $text") { box.deleteRule(r.id) } }
        }
    }
}

@Composable
private fun AddRule(box: MailboxState) {
    val p = Palette
    var kind by remember { mutableStateOf("sender") }
    var value by remember { mutableStateOf("") }
    var sectionId by remember { mutableStateOf(box.sections.getOrNull(1)?.id ?: box.sections.first().id) }
    val v = value.trim()
    val valid = v.isNotEmpty() && (kind != "sender" || EMAIL.matches(v)) && (kind != "domain" || DOMAIN.matches(v))
    fun add() {
        if (!valid) return
        box.addRule(Rule(UUID.randomUUID().toString(), kind, v.lowercase(), sectionId, "you", true))
        value = ""
    }
    Card(Modifier.padding(top = Space.xs, bottom = Space.sm)) {
        Text("Add a rule", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = Space.md))
        Menu(KINDS.first { it.first == kind }.second, "When", KINDS.map { it.second }) { i -> kind = KINDS[i].first }
        Spacer(Modifier.size(Space.sm))
        Input(value, { value = it }, when (kind) { "sender" -> "ravi@acme.in"; "domain" -> "acme.in"; else -> "invoice" },
              type = if (kind == "subject") KeyboardType.Text else KeyboardType.Email, ime = ImeAction.Done, onIme = ::add, label = "Value")
        Row(Modifier.padding(top = Space.md), verticalAlignment = Alignment.CenterVertically) {
            Text("Put it in", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Spacer(Modifier.width(Space.sm))
            SectionPicker(box, sectionId, "Put it in") { sectionId = it }
            Spacer(Modifier.weight(1f))
            PrimaryButton("Add rule", Lucide.Plus, ::add, enabled = valid)
        }
    }
}

// ─── Sections ────────────────────────────────────────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.sections(box: MailboxState) {
    item { GroupHeading("Your sections", "In the order the menu shows them") }
    val counts = box.counts()
    items(box.sections.toList(), key = { it.id }) { s ->
        val i = box.sections.indexOf(s)
        SectionCard(box, s, counts[s.id] ?: 0, first = i == 0, last = i == box.sections.lastIndex)
    }
    item {
        GroupHeading("New section", null)
        var formKey by remember { mutableIntStateOf(0) }
        androidx.compose.runtime.key(formKey) {
            Card {
                SectionForm(Section("", "", Sorter.PALETTE.firstOrNull { c -> box.sections.none { it.color == c } } ?: Sorter.PALETTE[6], "tag", "", false, false),
                            submit = "Add section", onCancel = null) { look ->
                    box.addSection(look.copy(id = "s" + UUID.randomUUID().toString().take(8)))
                    formKey++
                }
            }
        }
        Note(Lucide.Info, "Hidden sections still sort mail; you can show them again here. Deleting a section you made sends its mail back through the rules, and removes rules that pointed at it.")
    }
}

@Composable
private fun SectionCard(box: MailboxState, s: Section, count: Int, first: Boolean, last: Boolean) {
    val p = Palette
    var editing by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    Card(Modifier.padding(bottom = Space.sm), bottom = if (editing) Space.lg else Space.xs) {
        Row(Modifier.alpha(if (s.hidden) 0.55f else 1f).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.small)).background(p.raised), contentAlignment = Alignment.Center) { SectionMark(s, 20.dp) }
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (!s.builtin) Text("Yours", style = MaterialTheme.typography.labelSmall, color = p.muted,
                                         modifier = Modifier.padding(start = Space.sm).clip(Pill).background(p.raised).padding(horizontal = 8.dp, vertical = 2.dp))
                    if (s.hidden) Text("Hidden", style = MaterialTheme.typography.labelSmall, color = p.muted, modifier = Modifier.padding(start = Space.sm))
                }
                Text("${s.description.ifEmpty { "No description" }} · $count in inbox", style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
        }
        Row(Modifier.padding(top = Space.xs).offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(Lucide.Pencil, "Edit ${s.name}") { editing = !editing }
            SmallIcon(if (s.hidden) Lucide.EyeOff else Lucide.Eye, if (s.hidden) "Show ${s.name}" else "Hide ${s.name}", enabled = s.id != "primary") {
                box.updateSection(s.id) { it.copy(hidden = !it.hidden) }
            }
            SmallIcon(Lucide.ArrowUp, "Move ${s.name} up", enabled = !first) { box.reorderSection(s.id, -1) }
            SmallIcon(Lucide.ArrowDown, "Move ${s.name} down", enabled = !last) { box.reorderSection(s.id, 1) }
            Spacer(Modifier.weight(1f))
            if (!s.builtin) Box(Modifier.offset(x = 24.dp)) { SmallIcon(Lucide.Trash2, "Delete ${s.name}") { confirming = true } }
        }
        if (editing) {
            Box(Modifier.padding(top = Space.md).fillMaxWidth().heightIn(min = 1.dp).background(p.outline))
            Spacer(Modifier.size(Space.md))
            SectionForm(s, submit = "Save", onCancel = { editing = false }) { look ->
                box.updateSection(s.id) { it.copy(name = look.name, description = look.description, color = look.color, icon = look.icon) }
                editing = false
            }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Delete ${s.name}?") },
        text = { Text("Its mail is sorted again by your other rules, and rules that send mail to ${s.name} are removed. No mail is deleted.") },
        confirmButton = { TextButton({ confirming = false; box.deleteSection(s.id) }) { Text("Delete section", color = p.danger, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton({ confirming = false }) { Text("Cancel", color = p.text) } },
        containerColor = p.surface,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionForm(initial: Section, submit: String, onCancel: (() -> Unit)?, onSave: (Section) -> Unit) {
    val p = Palette
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var color by remember { mutableStateOf(initial.color) }
    var icon by remember { mutableStateOf(Sorter.iconOf(initial)) }
    val ink = initial.copy(color = color).ink()
    fun save() { if (name.isNotBlank()) onSave(initial.copy(name = name.trim(), description = description.trim(), color = color, icon = icon)) }
    Input(name, { name = it.take(40) }, "Name, like Travel", capitalization = KeyboardCapitalization.Words, autofocus = onCancel != null, label = "Section name")
    Spacer(Modifier.size(Space.sm))
    Input(description, { description = it.take(120) }, "What goes here (optional)", capitalization = KeyboardCapitalization.Sentences,
          ime = ImeAction.Done, onIme = ::save, label = "Description")
    Text("Icon", style = MaterialTheme.typography.labelMedium, color = p.muted, modifier = Modifier.padding(top = Space.md, bottom = Space.xs))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in Sorter.SECTION_ICONS) {
            val on = icon == i
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(Radius.small)).background(if (on) p.raised else Color.Transparent)
                    .border(1.dp, if (on) p.strong else p.outline, RoundedCornerShape(Radius.small))
                    .clickable(role = Role.RadioButton, onClickLabel = ICON_LABEL[i]) { icon = i }
                    .semantics { selected = on; contentDescription = ICON_LABEL[i] ?: i }, contentAlignment = Alignment.Center) {
                Icon(Lucide.section(i), null, Modifier.size(19.dp), tint = if (on) ink else p.muted)
            }
        }
    }
    Text("Colour", style = MaterialTheme.typography.labelMedium, color = p.muted, modifier = Modifier.padding(top = Space.md, bottom = Space.xs))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (c in Sorter.PALETTE) {
            val on = color == c
            val swatch = initial.copy(color = c).ink()
            Box(Modifier.size(44.dp).clip(CircleShape).border(2.dp, if (on) p.text else Color.Transparent, CircleShape).padding(6.dp)
                    .clip(CircleShape).background(swatch).clickable(role = Role.RadioButton) { color = c }
                    .semantics { selected = on; contentDescription = if (c == Sorter.TEXT_COLOR) "Colour: text" else "Colour $c" })
        }
    }
    Row(Modifier.padding(top = Space.lg), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        if (onCancel != null) { SecondaryButton("Cancel", null, onCancel); Spacer(Modifier.width(Space.sm)) }
        PrimaryButton(submit, if (onCancel == null) Lucide.Plus else null, ::save, enabled = name.isNotBlank())
    }
}

// ─── Parts ───────────────────────────────────────────────────────────────────

@Composable
private fun GroupHeading(title: String, detail: String?) {
    Column(Modifier.padding(top = Space.lg, bottom = Space.sm)) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.muted)
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, bottom: androidx.compose.ui.unit.Dp = Space.lg, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Radius.small)
    Column(modifier.fillMaxWidth().widthIn(max = 720.dp).clip(shape).background(Palette.surface).border(1.dp, Palette.outline, shape)
               .padding(start = Space.lg, end = Space.lg, top = Space.md, bottom = bottom), content = content)
}

@Composable
private fun SectionChip(s: Section) {
    Row(Modifier.clip(Pill).background(Palette.raised).padding(horizontal = Space.md, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionMark(s, 15.dp); Spacer(Modifier.width(6.dp))
        Text(s.name, style = MaterialTheme.typography.labelMedium)
    }
}

/** A section chooser: the chip shows the current section; tapping lists them all (hidden ones too, as on the web). */
@Composable
private fun SectionPicker(box: MailboxState, value: String, label: String, onPick: (String) -> Unit) {
    val p = Palette
    var open by remember { mutableStateOf(false) }
    val current = box.section(value)
    Box {
        Row(Modifier.heightIn(min = 40.dp).clip(Pill).background(p.raised).clickable(role = Role.DropdownList) { open = true }
                .semantics { contentDescription = "$label, ${current?.name ?: "none"}" }.padding(start = Space.md, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (current != null) { SectionMark(current, 15.dp); Spacer(Modifier.width(6.dp)) }
            Text(current?.name ?: "Pick a section", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(Space.xs))
            Icon(Lucide.ChevronDown, null, Modifier.size(15.dp), tint = p.muted)
        }
        DropdownMenu(open, { open = false }, containerColor = p.raised) {
            for (s in box.sections) DropdownMenuItem(
                text = { Text(s.name, fontWeight = if (s.id == value) FontWeight.SemiBold else FontWeight.Normal) },
                leadingIcon = { SectionMark(s, 18.dp) },
                trailingIcon = if (s.id == value) ({ Icon(Lucide.Check, "Current", Modifier.size(16.dp), tint = p.text) }) else null,
                onClick = { open = false; onPick(s.id) },
            )
        }
    }
}

@Composable
private fun Menu(value: String, label: String, options: List<String>, onPick: (Int) -> Unit) {
    val p = Palette
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(Radius.small)
    Box {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(p.surface).border(1.dp, p.strong, shape)
                .clickable(role = Role.DropdownList) { open = true }.semantics { contentDescription = "$label, $value" }.padding(horizontal = Space.lg),
            verticalAlignment = Alignment.CenterVertically) {
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(Lucide.ChevronDown, null, Modifier.size(16.dp), tint = p.muted)
        }
        DropdownMenu(open, { open = false }, containerColor = p.raised) {
            options.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onPick(i) }) }
        }
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Icon(icon, label, Modifier.size(18.dp), tint = if (enabled) Palette.muted else Palette.faint.copy(alpha = 0.5f)) }

@Composable
private fun Note(icon: ImageVector, text: String) {
    Row(Modifier.padding(top = Space.lg).widthIn(max = 720.dp)) {
        Icon(icon, null, Modifier.size(15.dp).padding(top = 2.dp), tint = Palette.muted)
        Spacer(Modifier.width(Space.sm))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.muted)
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Palette.onAccent, checkedTrackColor = Palette.accent, checkedBorderColor = Palette.accent,
    uncheckedThumbColor = Palette.muted, uncheckedTrackColor = Palette.raised, uncheckedBorderColor = Palette.strong,
)
