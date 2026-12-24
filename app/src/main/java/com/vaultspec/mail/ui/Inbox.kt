package com.vaultspec.mail.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vaultspec.mail.data.Folder
import com.vaultspec.mail.data.Message
import com.vaultspec.mail.data.SampleMail
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.vaultspec.mail.sort.Person
import com.vaultspec.mail.data.MailSession
import com.vaultspec.mail.sort.Placement
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Section
import com.vaultspec.mail.sort.Sorter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import com.vaultspec.mail.data.Attachment
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.lifecycle.viewModelScope

// ─── State ───────────────────────────────────────────────────────────────────

/** What the list shows: one inbox section, a folder, or starred mail. */
sealed interface Place {
    data class InSection(val id: String) : Place
    data class InFolder(val folder: Folder) : Place
    data object Starred : Place
    data object Rules : Place
    data object Settings : Place
}

private enum class Filter(val label: String) { ALL("All"), UNREAD("Unread"), FILES("Has attachment") }

/**
 * The mailbox the screens show. The sample inbox is held in memory (moves, rules and stars last until the app closes,
 * as on the web). A signed-in mailbox fills from the phone's encrypted copy, then from the server; its changes go
 * back through [onState] and [onSettings], sealed by the session.
 */
class MailboxState(inbox: SampleMail.Inbox, val live: Boolean = false, addresses: List<String> = emptyList()) {
    /** Active addresses, the main one first; Settings updates them. */
    var addresses by mutableStateOf(addresses)
    val me = inbox.me
    /** Your own addresses: replies come from the one a message was sent to, and reply all leaves them out. */
    val mine: List<String> get() = addresses.ifEmpty { listOf(me.email) }
    val contacts = inbox.contacts
    val messages = mutableStateListOf<Message>().apply { addAll(inbox.messages.sortedByDescending { it.date }) }
    val sections = mutableStateListOf<Section>().apply { addAll(Sorter.DEFAULT_SECTIONS) }
    val rules = mutableStateListOf<Rule>().apply { addAll(inbox.rules) }
    var onState: ((Message) -> Unit)? = null
    var onSettings: (() -> Unit)? = null

    fun placement(m: Message): Placement = Sorter.classify(m.sortable, rules, sections, contacts)
    fun section(id: String) = sections.firstOrNull { it.id == id }

    fun inPlace(place: Place): List<Message> = when (place) {
        is Place.InSection -> messages.filter { it.folder == "inbox" && placement(it).sectionId == place.id }
        is Place.InFolder -> messages.filter { it.folder == place.folder.id }
        Place.Starred -> messages.filter { it.starred && it.folder != "trash" }
        Place.Rules, Place.Settings -> emptyList()
    }

    fun unread(place: Place) = inPlace(place).count { it.unread }

    fun update(id: String, change: (Message) -> Message) {
        val i = messages.indexOfFirst { it.id == id }
        if (i < 0) return
        val before = messages[i]
        val after = change(before)
        messages[i] = after
        if (before.unread != after.unread || before.starred != after.starred || before.folder != after.folder || before.sectionOverride != after.sectionOverride)
            onState?.invoke(after)
    }

    /** New and changed mail from a sync. A message already open keeps its decrypted body; its state comes from the server. */
    fun synced(upserts: List<Message>, deletes: List<String>) {
        val gone = deletes.toSet()
        val byId = upserts.associateBy { it.id }.toMutableMap()
        val kept = messages.filter { it.id !in gone }.map { m ->
            val u = byId.remove(m.id) ?: return@map m
            if (m.bodyLoaded) u.copy(body = m.body, html = m.html, attachments = m.attachments, bodyLoaded = true) else u
        }
        val all = (byId.values + kept).sortedByDescending { it.date }
        messages.clear(); messages.addAll(all)
    }

    /** Sections and rules from the account's shared settings. */
    fun settings(s: List<Section>, r: List<Rule>) {
        sections.clear(); sections.addAll(s)
        rules.clear(); rules.addAll(r)
    }

    /** Move one message, or with [always] every message from its sender (a rule you can edit in Sorting). Out of Spam too, as on the web. */
    fun move(m: Message, sectionId: String, always: Boolean) {
        if (always) addRule(Rule(UUID.randomUUID().toString(), "sender", m.from.email.lowercase(), sectionId, "you", true))
        else update(m.id) { it.copy(sectionOverride = sectionId, folder = if (it.folder == "spam") "inbox" else it.folder) }
    }

    // Sections and rules: the same edits as the web's store, saved to the account's shared settings

    private fun setRules(list: List<Rule>) { rules.clear(); rules.addAll(list); onSettings?.invoke() }
    private fun setSections(list: List<Section>) { sections.clear(); sections.addAll(list); onSettings?.invoke() }
    private fun <T> swap(list: List<T>, i: Int, by: Int): List<T> {
        val j = i + by
        if (i < 0 || j < 0 || j >= list.size) return list
        return list.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
    }

    /** A new rule goes first. It now decides for that sender, so hand moves that would hide it are cleared. */
    fun addRule(rule: Rule) {
        val v = rule.value.lowercase()
        if (rule.kind == "sender" || rule.kind == "domain") {
            messages.filter { val e = it.from.email.lowercase(); if (rule.kind == "sender") e == v else e.endsWith("@$v") }
                .forEach { update(it.id) { x -> x.copy(sectionOverride = null, folder = if (x.folder == "spam") "inbox" else x.folder) } }
        }
        setRules(Sorter.addRule(rules.toList(), rule))
    }
    fun updateRule(id: String, change: (Rule) -> Rule) = setRules(rules.map { if (it.id == id) change(it) else it })
    fun deleteRule(id: String) = setRules(rules.filterNot { it.id == id })
    /** Moves a rule within its own group (yours, or built in). */
    fun reorderRule(id: String, by: Int) {
        val r = rules.firstOrNull { it.id == id } ?: return
        val group = rules.filter { it.source == r.source }
        val other = group.getOrNull(group.indexOf(r) + by) ?: return
        setRules(swap(rules.toList(), rules.indexOf(r), rules.indexOf(other) - rules.indexOf(r)))
    }

    fun addSection(section: Section) = setSections(sections + section)
    fun updateSection(id: String, change: (Section) -> Section) = setSections(sections.map { if (it.id == id) change(it) else it })
    fun reorderSection(id: String, by: Int) = setSections(swap(sections.toList(), sections.indexOfFirst { it.id == id }, by))
    /** Only sections you made. Its mail goes back through the rules, and rules that pointed at it go. */
    fun deleteSection(id: String) {
        if (sections.firstOrNull { it.id == id }?.builtin != false) return
        messages.filter { it.sectionOverride == id }.forEach { update(it.id) { x -> x.copy(sectionOverride = null) } }
        val keep = rules.filterNot { it.sectionId == id }
        rules.clear(); rules.addAll(keep)
        setSections(sections.filterNot { it.id == id })
    }

    fun remove(id: String) { messages.removeAll { it.id == id } }

    /** How many inbox messages each section holds now. */
    fun counts(): Map<String, Int> = messages.filter { it.folder == "inbox" }.groupingBy { placement(it).sectionId }.eachCount()
}

/** How the signed-in mailbox is getting on with the server. */
enum class SyncStatus { SYNCING, OK, OFFLINE }

// ─── App ─────────────────────────────────────────────────────────────────────

/** Keeps the inbox, the open place and the open message through rotation, theme changes and resizing. */
class MailViewModel(private val app: android.app.Application) : androidx.lifecycle.AndroidViewModel(app) {
    private var made: MailboxState? = null
    private var live: MailSession? = null
    var place by mutableStateOf<Place>(Place.InSection("primary"))
    var openId by mutableStateOf<String?>(null)
    var settingsTab by mutableStateOf(0)
    /** The guided look around is on screen */
    var touring by mutableStateOf(false)
    private var ops: AccountOps? = null
    /** Settings' account: the signed-in one, or the sample's. Address changes reach the mailbox's From choices. */
    fun accountOps(box: MailboxState): AccountOps = ops ?: (live?.let { s -> LiveAccount(s) { box.addresses = it } } ?: SampleAccount()).also { ops = it }
    var status by mutableStateOf(SyncStatus.SYNCING)
        private set
    var refreshing by mutableStateOf(false)
        private set
    /** Open messages whose body couldn't be fetched (offline); they open when a sync works again. */
    val notDownloaded = mutableStateListOf<String>()
    /** Set when a message couldn't be opened or a change couldn't be saved; the screen shows it once. */
    var problem by mutableStateOf<String?>(null)

    fun box(session: MailSession?): MailboxState = made ?: (if (session == null) MailboxState(SampleMail.load(app)) else {
        live = session
        val name = session.account.username ?: session.addresses.firstOrNull().orEmpty()
        MailboxState(SampleMail.Inbox(Person(name, session.addresses.firstOrNull().orEmpty()), emptyList(), emptyList(), emptyList()), true, session.addresses).apply {
            // Signed in: start from the copy on the phone (works offline), like the web's empty rules until settings load
            rules.clear()
            session.cachedSettings()?.let { settings(it.sections, it.rules) }
            synced(session.cached(), emptyList())
            if (session.offline) status = SyncStatus.OFFLINE
            onState = { m -> viewModelScope.launch { save { session.saveState(m) } } }
            onSettings = { viewModelScope.launch { save { session.saveSettings(sections.toList(), rules.toList()) } } }
            viewModelScope.launch {
                runCatching { session.loadSettings() }.getOrNull()?.let { settings(it.sections, it.rules) }
                sync()
            }
        }
    }).also { made = it }

    private suspend fun save(block: suspend () -> Unit) {
        try { block() } catch (e: com.vaultspec.mail.net.MailOfflineException) { status = SyncStatus.OFFLINE }
        catch (e: Exception) { android.util.Log.w("VaultSpecMail", "Could not save", e); problem = "That change couldn't be saved. Try again." }
    }

    /** Pulls new mail and changes made on other devices. */
    suspend fun sync() {
        val session = live ?: return
        val box = made ?: return
        try {
            // Changes made while offline go first, so the pull doesn't put the old state back
            for (m in box.messages.toList()) if (m.remote && session.unsaved(m)) session.saveState(m)
            val c = session.pull()
            if (c.upserts.isNotEmpty() || c.deletes.isNotEmpty()) box.synced(c.upserts, c.deletes)
            status = SyncStatus.OK
            if (notDownloaded.isNotEmpty()) { val ids = notDownloaded.toList(); notDownloaded.clear(); ids.filter { it == openId }.forEach(::openBody) }
        } catch (e: me.vaultspec.account.AccountOfflineException) { status = SyncStatus.OFFLINE }
        catch (e: com.vaultspec.mail.net.MailOfflineException) { status = SyncStatus.OFFLINE }
        catch (e: Exception) { android.util.Log.w("VaultSpecMail", "Sync failed", e); status = SyncStatus.OFFLINE }
    }

    fun refresh() = viewModelScope.launch { refreshing = true; sync(); refreshing = false }

    /** Fetches (once) and decrypts the whole message while it's open. */
    fun openBody(id: String) {
        val session = live ?: return
        val box = made ?: return
        val m = box.messages.firstOrNull { it.id == id } ?: return
        if (!m.remote || m.bodyLoaded) return
        viewModelScope.launch {
            try {
                val full = session.body(id)
                box.messages.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { i ->
                    val now = box.messages[i]
                    box.messages[i] = full.copy(unread = now.unread, starred = now.starred, folder = now.folder, sectionOverride = now.sectionOverride)
                }
            } catch (e: com.vaultspec.mail.net.MailOfflineException) {
                status = SyncStatus.OFFLINE
                if (id !in notDownloaded) notDownloaded += id
            } catch (e: Exception) {
                android.util.Log.w("VaultSpecMail", "Could not open the message", e)
                box.update(id) { it.copy(body = listOf("This message couldn't be opened on this device."), bodyLoaded = true) }
            }
        }
    }

    fun file(id: String, index: Int) = live?.file(id, index)

    /** What's being written, with the composer's title; null when the composer is closed. */
    var draft by mutableStateOf<Pair<com.vaultspec.mail.data.Draft, String>?>(null)

    /** The decrypted files of an open message (for forwarding, or editing a draft). */
    fun outFiles(id: String) = live?.outFiles(id).orEmpty()

    /** Sends; returns what to say when it worked, or null after setting [problem] (the composer stays open). */
    suspend fun send(d: com.vaultspec.mail.data.Draft): String? {
        val box = made ?: return null
        val session = live
        if (session == null) {
            // The sample inbox: kept on this screen only
            box.messages.add(0, Message(id = d.id ?: java.util.UUID.randomUUID().toString(), from = box.me.copy(email = d.from.ifEmpty { box.me.email }),
                to = d.to, cc = d.cc, subject = d.subject.ifBlank { "(No subject)" }, body = d.text.split(Regex("\n{2,}")).map { it.trim() }.filter { it.isNotEmpty() },
                date = System.currentTimeMillis(), folder = "sent", e2e = (d.to + d.cc).all { isVaultSpecAddress(it.email) }))
            d.id?.let { id -> box.messages.removeAll { it.id == id && it.folder == "drafts" } }
            return "Sent (sample: nothing left this phone)"
        }
        return try {
            val e2e = session.send(d)
            sync()
            if (e2e) "Sent, end-to-end encrypted" else "Sent"
        } catch (e: com.vaultspec.mail.net.MailOfflineException) { status = SyncStatus.OFFLINE; problem = "You're offline. Your message is still here."; null }
        catch (e: MailSession.SendException) { problem = e.message; null }
        catch (e: com.vaultspec.mail.net.MailException) { problem = e.message ?: "Couldn't send. Your message is still here."; null }
        catch (e: Exception) { android.util.Log.w("VaultSpecMail", "Could not send", e); problem = "Couldn't send. Your message is still here."; null }
    }

    /** Keeps what was written as a draft, encrypted to your own key. Returns what to say. */
    fun saveDraft(d: com.vaultspec.mail.data.Draft, said: (String) -> Unit) {
        val box = made ?: return
        val session = live
        if (session == null) {
            val id = d.id ?: java.util.UUID.randomUUID().toString()
            box.messages.removeAll { it.id == id }
            box.messages.add(0, Message(id = id, from = box.me, to = d.to, cc = d.cc, subject = d.subject.ifBlank { "(No subject)" },
                body = d.text.split(Regex("\n{2,}")).map { it.trim() }.filter { it.isNotEmpty() }, date = System.currentTimeMillis(), folder = "drafts"))
            said("Draft saved"); return
        }
        viewModelScope.launch {
            try { session.saveDraft(d); sync(); said("Draft saved, encrypted") }
            catch (e: com.vaultspec.mail.net.MailOfflineException) { status = SyncStatus.OFFLINE; draft = d to "Draft"; problem = "You're offline, so the draft wasn't saved. It's still open." }
            catch (e: Exception) { android.util.Log.w("VaultSpecMail", "Could not save the draft", e); draft = d to "Draft"; problem = "Couldn't save the draft: ${e.message}" }
        }
    }

    /** Which tab the Sorting screen opens on: 0 rules, 1 sections. */
    var sortingTab by mutableStateOf(0)

    /** Deleting for good is sent explicitly (never inferred from a message missing here). Returns false if it failed. */
    suspend fun deleteForever(id: String): Boolean {
        val box = made ?: return false
        val session = live
        if (session != null) {
            try { session.remove(id) }
            catch (e: com.vaultspec.mail.net.MailOfflineException) { status = SyncStatus.OFFLINE; problem = "You're offline. Delete it again once you're connected."; return false }
            catch (e: Exception) { android.util.Log.w("VaultSpecMail", "Could not delete", e); problem = "That message couldn't be deleted. Try again."; return false }
        }
        box.remove(id)
        return true
    }
}

/** The mailbox: [live] when signed in, null for the sample inbox. [onLeave] signs out, or leaves the sample. */
@Composable
fun MailApp(live: MailSession?, onLeave: suspend () -> Unit) {
    val vm: MailViewModel = androidx.lifecycle.viewmodel.compose.viewModel(key = live?.account?.id ?: "sample")
    val box = remember(vm) { vm.box(live) }
    var place by vm::place
    var openId by vm::openId
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun open(m: Message) { openId = m.id; box.update(m.id) { it.copy(unread = false) } }
    fun go(p: Place) { place = p; openId = null }
    val context = androidx.compose.ui.platform.LocalContext.current
    var saving by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val saveTo = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val (id, index) = saving ?: return@rememberLauncherForActivityResult
        saving = null
        val f = vm.file(id, index)
        if (uri == null || f == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(f.data) } != null }.getOrDefault(false)
            }
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(if (ok) "Saved ${f.name}" else "Couldn't save ${f.name}")
        }
    }
    val sync = if (box.live) ListSync(vm.status, vm.refreshing) { vm.refresh() } else null
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val targets = remember { TourTargets() }
    val who = live?.account?.id ?: "sample"
    // The guided look around: once per mailbox on this phone (a signed-in one once its mail is here), and again from Settings
    val hasMail = box.messages.isNotEmpty()
    LaunchedEffect(who, hasMail) {
        if ((box.live && !hasMail) || TourSeen.get(context, who)) return@LaunchedEffect
        kotlinx.coroutines.delay(700)
        vm.touring = true
    }
    var confirmDelete by remember { mutableStateOf<Message?>(null) }

    // Signed in: the open message is fetched and decrypted; new mail is checked every 15 seconds while Mail is on screen
    LaunchedEffect(openId) { openId?.let(vm::openBody) }
    if (box.live) {
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) { kotlinx.coroutines.delay(15_000); vm.sync() }
            }
        }
    }
    LaunchedEffect(vm.problem) {
        val said = vm.problem ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(said)
        vm.problem = null
    }

    fun say(text: String) { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) } }
    fun later(what: String) = scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("$what comes in a later update.") }
    fun toFolder(m: Message, folder: Folder, said: String) {
        val before = m.folder
        box.update(m.id) { it.copy(folder = folder.id) }
        openId = null
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(said, actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                box.update(m.id) { it.copy(folder = before) }
        }
    }

    val actions = ReaderActions(
        archive = { toFolder(it, Folder.ARCHIVE, "Archived") },
        spam = { toFolder(it, Folder.SPAM, "Moved to Spam") },
        delete = { toFolder(it, Folder.TRASH, "Moved to Trash") },
        star = { m -> box.update(m.id) { it.copy(starred = !it.starred) } },
        markUnread = { m -> box.update(m.id) { it.copy(unread = true) }; openId = null },
        move = { m, section, always ->
            box.move(m, section, always)
            val name = box.section(section)?.name ?: section
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(if (always) "Mail from ${m.from.email} will go to $name" else "Moved to $name")
            }
        },
        reply = { vm.draft = Drafts.reply(it, box.mine, all = false) to if (it.folder == "sent") "New message" else "Reply" },
        replyAll = { vm.draft = Drafts.reply(it, box.mine, all = true) to "Reply all" },
        forward = { vm.draft = Drafts.forward(it, vm.outFiles(it.id), box.mine) to "Forward" },
        editDraft = { vm.draft = Drafts.edit(it, vm.outFiles(it.id)) to "Draft" },
        saveFile = { m, a -> saving = m.id to a.index; saveTo.launch(a.name) },
        toFolder = { m, f -> toFolder(m, f, when (f) {
            Folder.INBOX -> if (m.folder == "spam") "Moved to your inbox. Not spam." else "Moved to your inbox"
            Folder.SENT -> "Restored to Sent"
            else -> "Moved to ${f.label}"
        }) },
        deleteForever = { m -> confirmDelete = m },
        later = { later(it) },
    )
    confirmDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete forever?") },
            text = { Text("\"${m.subject}\" is removed from every device and from the server. This can't be undone.") },
            confirmButton = {
                TextButton({
                    confirmDelete = null
                    scope.launch {
                        if (vm.deleteForever(m.id)) {
                            if (openId == m.id) openId = null
                            snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("Deleted forever")
                        }
                    }
                }) { Text("Delete forever", color = Palette.danger, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel", color = Palette.text) } },
            containerColor = Palette.surface,
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalTour provides targets) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.background)) {
        val wide = maxWidth >= 840.dp
        val open = box.messages.firstOrNull { it.id == openId }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(288.dp).fillMaxHeight().background(Palette.side).windowInsetsPadding(WindowInsets.systemBars)) {
                    Drawer(box, place, ::go, onCompose = { vm.draft = com.vaultspec.mail.data.Draft() to "New message" }, onLeave = onLeave,
                           onEditSections = { vm.sortingTab = 1; go(Place.Rules) }, onRules = { vm.sortingTab = 0 })
                }
                VerticalRule()
                if (place == Place.Rules || place == Place.Settings) {
                    Box(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.systemBars), contentAlignment = Alignment.TopCenter) {
                        if (place == Place.Rules) SortingScreen(box, vm.sortingTab, { vm.sortingTab = it }, onMenu = null)
                        else SettingsScreen(vm.accountOps(box), vm.settingsTab, { vm.settingsTab = it }, onMenu = null, notify = ::say, onTour = { go(Place.InSection("primary")); vm.touring = true })
                    }
                } else {
                    Box(Modifier.width(380.dp).fillMaxHeight().windowInsetsPadding(WindowInsets.systemBars)) {
                        MessageList(box, place, openId, onMenu = null, onOpen = ::open, onCompose = null, sync = sync)
                    }
                    VerticalRule()
                    Box(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.systemBars)) {
                        if (open != null) Reader(box, open, actions, onBack = null, notDownloaded = open.id in vm.notDownloaded) else ReaderEmpty()
                    }
                }
            }
        } else {
            BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
            BackHandler(!drawer.isOpen && open != null) { openId = null }
            ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = {
                    ModalDrawerSheet(drawerContainerColor = Palette.side, drawerShape = RoundedCornerShape(topEnd = Radius.large, bottomEnd = Radius.large),
                                     modifier = Modifier.width(304.dp)) {
                        Drawer(box, place, { scope.launch { drawer.close() }; go(it) }, onCompose = { scope.launch { drawer.close() }; vm.draft = com.vaultspec.mail.data.Draft() to "New message" }, onLeave = onLeave,
                               onEditSections = { scope.launch { drawer.close() }; vm.sortingTab = 1; go(Place.Rules) }, onRules = { vm.sortingTab = 0 })
                    }
                },
            ) {
                val menu = { scope.launch { drawer.open() }; Unit }
                AnimatedContent(open?.id, label = "reader", transitionSpec = {
                    if (targetState != null) (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(200))) togetherWith fadeOut(tween(120))
                    else fadeIn(tween(200)) togetherWith (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(160)))
                }) { id ->
                    val m = box.messages.firstOrNull { it.id == id }
                    Box(Modifier.fillMaxSize().background(Palette.background).statusBarsPadding()) {
                        when {
                            m != null -> Reader(box, m, actions, onBack = { openId = null }, notDownloaded = m.id in vm.notDownloaded)
                            place == Place.Rules -> SortingScreen(box, vm.sortingTab, { vm.sortingTab = it }, onMenu = menu)
                            place == Place.Settings -> SettingsScreen(vm.accountOps(box), vm.settingsTab, { vm.settingsTab = it }, onMenu = menu, notify = ::say, onTour = { go(Place.InSection("primary")); vm.touring = true })
                            else -> MessageList(box, place, null, onMenu = menu, onOpen = ::open, onCompose = { vm.draft = com.vaultspec.mail.data.Draft() to "New message" }, sync = sync)
                        }
                    }
                }
            }
        }
        vm.draft?.let { (d, title) ->
            fun say(text: String) = scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) }
            ComposeScreen(d, title, box.mine,
                onSend = { out -> val said = vm.send(out); if (said != null) { vm.draft = null; if (openId == out.id) openId = null; say(said) }; said != null },
                onClose = { out -> vm.draft = null; if (out != null) vm.saveDraft(out) { say(it) } },
                onDiscard = { vm.draft = null; say(if (d.id != null) "Changes discarded. The saved draft is still in Drafts." else "Discarded") })
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = if (wide || vm.draft != null) 16.dp else 88.dp))
        if (vm.touring) {
            val primary = Place.InSection("primary")
            fun firstMail() = box.inPlace(primary).let { l -> l.firstOrNull { it.unread } ?: l.firstOrNull() }
            fun drawerOpen(on: Boolean) { if (!wide) scope.launch { if (on) drawer.open() else drawer.close() } }
            val steps = listOf(
                TourStep("A quick look around",
                         "${if (box.live) "Your mailbox" else "This sample mailbox"} sorts and opens mail on this phone. Here's where things are; it takes under a minute.",
                         before = { vm.draft = null; drawerOpen(false); if (place != primary) go(primary) else openId = null }),
                TourStep("Sections sort themselves",
                         "Primary, Work, Transactional and the rest are worked out here, after each message is decrypted. The server never learns what your mail is about.",
                         target = { it.around("section:") }, before = { openId = null; drawerOpen(true) }),
                TourStep("Unopened mail stays sealed",
                         "Mail you haven't opened keeps a band of tint, like the inside of a security envelope. It lifts once you open it.",
                         target = { it["row.unread"] }, before = { drawerOpen(false); openId = null }),
                TourStep("Who it was sealed for",
                         "Every message says which of your addresses it was sealed for, how, and that it was opened only on this phone.",
                         target = { it["env"] }, before = { firstMail()?.let { if (openId != it.id) open(it) } }),
                TourStep("It always says why",
                         "This line explains why a message is in its section. Not right? Move it once and tick \"Always\", and mail from that sender follows.",
                         target = { it["why"] }),
                TourStep("Write a message",
                         "Mail to other VaultSpec addresses is encrypted end to end.",
                         target = { it[if (wide) "compose.side" else "compose.list"] }, before = { if (!wide) openId = null }),
                TourStep("Make it yours",
                         "Your addresses, password, recovery and theme live in Settings. You can replay this tour from there.",
                         target = { it["settings"] }, before = { drawerOpen(true); targets.reveal = "settings" }),
            )
            TourOverlay(steps, targets) { vm.touring = false; targets.reveal = null; drawerOpen(false); TourSeen.set(context, who) }
        }
    }
    }
}

@Composable
private fun VerticalRule() = Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.outline))

// ─── Drawer ──────────────────────────────────────────────────────────────────

@Composable
private fun Drawer(box: MailboxState, place: Place, go: (Place) -> Unit, onCompose: () -> Unit, onLeave: suspend () -> Unit,
                   onEditSections: () -> Unit = {}, onRules: () -> Unit = {}) {
    var confirming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = Space.md, vertical = Space.lg)) {
        Row(Modifier.padding(start = Space.sm, bottom = Space.lg), verticalAlignment = Alignment.CenterVertically) {
            MailLogo(30.dp)
            Spacer(Modifier.width(Space.md))
            Text("VaultSpec Mail", style = MaterialTheme.typography.titleMedium)
        }
        PrimaryButton("New message", Lucide.PenLine, onCompose, Modifier.fillMaxWidth().tourTarget("compose.side"))

        Row(Modifier.padding(top = Space.md), verticalAlignment = Alignment.CenterVertically) {
            Text("Sections", style = MaterialTheme.typography.labelMedium, color = Palette.muted,
                 modifier = Modifier.weight(1f).padding(start = Space.sm).semantics { heading() })
            TextButton(onEditSections, Modifier.semantics { contentDescription = "Edit sections" }) {
                Text("Edit", style = MaterialTheme.typography.labelMedium, color = Palette.accentText)
            }
        }
        for (s in box.sections.filterNot { it.hidden }) {
            val p = Place.InSection(s.id)
            DrawerItem(s.name, place == p, box.unread(p), onClick = { go(p) }, Modifier.tourTarget("section:${s.id}")) { SectionMark(s, 18.dp) }
        }
        DrawerHeading("Folders")
        DrawerItem("Starred", place == Place.Starred, 0, onClick = { go(Place.Starred) }) { DrawerIcon(Lucide.Star) }
        for ((folder, icon) in listOf(Folder.DRAFTS to Lucide.FileText, Folder.SENT to Lucide.Send, Folder.ARCHIVE to Lucide.Archive,
                                      Folder.SPAM to Lucide.OctagonAlert, Folder.TRASH to Lucide.Trash2)) {
            val p = Place.InFolder(folder)
            val count = if (folder == Folder.DRAFTS) box.inPlace(p).size else if (folder == Folder.SPAM) box.unread(p) else 0
            DrawerItem(folder.label, place == p, count, onClick = { go(p) }) { DrawerIcon(icon) }
        }
        Spacer(Modifier.height(Space.lg))
        DrawerItem("Sorting rules", place == Place.Rules, 0, onClick = { onRules(); go(Place.Rules) }) { DrawerIcon(Lucide.SlidersHorizontal) }
        DrawerItem("Settings", place == Place.Settings, 0, onClick = { go(Place.Settings) }, Modifier.tourTarget("settings")) { DrawerIcon(Lucide.Settings) }

        HorizontalDivider(Modifier.padding(vertical = Space.md), color = Palette.outline)
        Row(Modifier.padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
            Avatar(box.me.name, box.me.email, 40.dp)
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                Text(box.me.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(box.me.email, style = MaterialTheme.typography.bodySmall, color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton({ if (box.live) confirming = true else scope.launch { onLeave() } }) {
                Icon(Lucide.LogOut, if (box.live) "Sign out" else "Leave sample mail", Modifier.size(18.dp), tint = Palette.muted)
            }
        }
        if (box.live) {
            for (a in box.addresses.drop(1)) {
                Text(a, style = MaterialTheme.typography.bodySmall, color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                     modifier = Modifier.padding(start = 64.dp, top = Space.xs, end = Space.sm))
            }
            Text("Your keys were opened on this phone. Messages are decrypted here; the copy kept on the phone stays encrypted.",
                 style = MaterialTheme.typography.bodySmall, color = Palette.muted, modifier = Modifier.padding(start = Space.sm, top = Space.md, end = Space.sm))
        } else {
            Text("Sample mail: every person and message here is made up.", style = MaterialTheme.typography.bodySmall, color = Palette.muted,
                 modifier = Modifier.padding(start = Space.sm, top = Space.md, end = Space.sm))
        }
        if (confirming) {
            AlertDialog(
                onDismissRequest = { confirming = false },
                containerColor = Palette.raised,
                title = { Text("Sign out on this phone?") },
                text = { Text("Your keys and everything Mail stored on this phone are removed. Your mail stays safe on VaultSpec; sign in again to open it.") },
                confirmButton = { TextButton({ confirming = false; scope.launch { onLeave() } }) { Text("Sign out", color = Palette.danger) } },
                dismissButton = { TextButton({ confirming = false }) { Text("Cancel", color = Palette.text) } },
            )
        }
    }
}

@Composable
private fun DrawerHeading(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = Palette.muted,
         modifier = Modifier.padding(start = Space.sm, top = Space.xl, bottom = Space.xs).semantics { heading() })

@Composable
private fun DrawerIcon(icon: ImageVector) = Icon(icon, null, Modifier.size(18.dp), tint = Palette.muted)

@Composable
private fun DrawerItem(label: String, selected: Boolean, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier, lead: @Composable () -> Unit) {
    val p = Palette
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.small)).background(if (selected) p.pressed else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick).semantics(mergeDescendants = true) {
                this.selected = selected
                if (count > 0) stateDescription = "$count unread"
            }
            .padding(horizontal = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterStart) { lead() }
        Spacer(Modifier.width(Space.sm))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
             fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) p.text else p.body)
        if (count > 0) Text("$count", style = MaterialTheme.typography.labelMedium, color = if (selected) p.text else p.muted)
    }
}

// ─── List ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageList(box: MailboxState, place: Place, selectedId: String?, onMenu: (() -> Unit)?, onOpen: (Message) -> Unit,
                        onCompose: (() -> Unit)?, sync: ListSync? = null) {
    val p = Palette
    var query by remember(place) { mutableStateOf("") }
    var filter by remember(place) { mutableStateOf(Filter.ALL) }
    val section = (place as? Place.InSection)?.let { box.section(it.id) }
    val (title, description) = when (place) {
        is Place.InSection -> (section?.name ?: "") to "${section?.description ?: ""} Sorted on this device."
        is Place.InFolder -> place.folder.label to when (place.folder) {
            Folder.SPAM -> "Mail that looked like spam when it arrived. Nothing here is opened for you."
            Folder.TRASH -> "Deleted mail."
            else -> null
        }
        Place.Starred -> "Starred" to null
        Place.Rules, Place.Settings -> "" to null
    }
    val all = box.inPlace(place)
    val shown = all.filter { m ->
        (filter != Filter.UNREAD || m.unread) && (filter != Filter.FILES || m.attachments.isNotEmpty()) &&
            (query.isBlank() || listOf(m.from.name, m.from.email, m.subject, m.preview).any { it.contains(query.trim(), ignoreCase = true) })
    }

    Scaffold(
        containerColor = p.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = { if (onCompose != null) PrimaryButton("New message", Lucide.PenLine, onCompose, Modifier.navigationBarsPadding().tourTarget("compose.list"), tall = true) },
    ) { pad ->
      val list: @Composable () -> Unit = {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                Column(Modifier.padding(start = Space.lg, end = Space.lg, top = Space.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                        if (onMenu != null) {
                            IconButton(onMenu, Modifier.padding(end = Space.xs).offset(x = (-12).dp)) {
                                Icon(Lucide.Menu, "Sections and folders", tint = p.text)
                            }
                        }
                        if (section != null) { SectionMark(section, 24.dp); Spacer(Modifier.width(Space.md)) }
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    }
                    if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium, color = p.muted)
                    if (sync?.status == SyncStatus.OFFLINE) {
                        Row(Modifier.padding(top = Space.md).fillMaxWidth().clip(RoundedCornerShape(Radius.small)).background(p.raised)
                                .padding(horizontal = Space.md, vertical = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Lucide.CloudOff, null, Modifier.size(16.dp), tint = p.muted)
                            Spacer(Modifier.width(Space.sm))
                            Text("Offline. Showing the mail kept on this phone.", style = MaterialTheme.typography.bodySmall, color = p.muted)
                        }
                    }
                    SearchField(query, { query = it }, "Search ${title.ifEmpty { "mail" }}", Modifier.padding(top = Space.lg))
                    Row(Modifier.padding(top = Space.md, bottom = Space.md).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        for (f in Filter.entries) Chip(f.label, filter == f) { filter = f }
                    }
                }
                HorizontalDivider(color = p.outline)
            }
            if (shown.isEmpty()) item { EmptyList(all.isEmpty(), title, box.live && box.messages.isEmpty(), sync?.status) }
            val firstUnread = shown.firstOrNull { it.unread }?.id
            items(shown, key = { it.id }) { m ->
                Box(if (m.id == firstUnread) Modifier.tourTarget("row.unread") else Modifier) { MessageRow(m, m.id == selectedId) { onOpen(m) } }
            }
        }
      }
        if (sync == null) Box(Modifier.padding(pad)) { list() }
        else PullToRefreshBox(sync.refreshing, sync.onRefresh, Modifier.fillMaxSize().padding(pad)) { list() }
    }
}

/** Pull to refresh and the offline note, for a signed-in mailbox. */
class ListSync(val status: SyncStatus, val refreshing: Boolean, val onRefresh: () -> Unit)

@Composable
private fun EmptyList(nothingHere: Boolean, title: String, emptyMailbox: Boolean, status: SyncStatus?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Lucide.Inbox, null, Modifier.size(28.dp), tint = Palette.faint)
        Spacer(Modifier.height(Space.md))
        if (emptyMailbox && nothingHere) {
            Text(if (status == SyncStatus.SYNCING) "Getting your mail" else "No mail yet", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            Text(if (status == SyncStatus.SYNCING) "Each message is decrypted on this phone as it arrives."
                 else "Mail sent to your addresses lands here, sorted on this phone. Pull down to check again.",
                 style = MaterialTheme.typography.bodySmall, color = Palette.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.xs))
            return@Column
        }
        Text(if (nothingHere) "Nothing in $title" else "No mail matches", style = MaterialTheme.typography.titleSmall)
        Text(if (nothingHere) "Mail you move here, or that a rule sends here, shows up in this list." else "Try another word, or clear the filter.",
             style = MaterialTheme.typography.bodySmall, color = Palette.muted, modifier = Modifier.padding(top = Space.xs))
    }
}

@Composable
private fun MessageRow(m: Message, selected: Boolean, onClick: () -> Unit) {
    val p = Palette
    // Your own mail is listed by who it's to, as on the web
    val outgoing = m.folder == "sent" || m.folder == "drafts"
    val person = if (outgoing) m.to.firstOrNull() ?: m.from else m.from
    // Unopened mail keeps a band of tint at its edge; it lifts when the message is opened
    val band by androidx.compose.animation.core.animateFloatAsState(if (m.unread) 1f else 0f,
        androidx.compose.animation.core.tween(if (reducedMotion()) 150 else 500), label = "tint")
    Column {
        Row(
            Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                .background(if (selected) p.raised else Color.Transparent).clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { if (m.unread) stateDescription = "Unread" },
        ) {
            Box(Modifier.width(10.dp).fillMaxHeight().background(p.tint.copy(alpha = 0.08f * band)).securityTint(p.tint, { band }))
            Column(Modifier.weight(1f).padding(start = 12.dp, end = Space.lg, top = 11.dp, bottom = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(buildAnnotatedString {
                                 val name = person.name.ifEmpty { person.email }
                                 when (m.folder) {
                                     "sent" -> append("To $name")
                                     "drafts" -> { withStyle(SpanStyle(color = p.text, fontWeight = FontWeight.Bold)) { append("Draft") }; append(" · $name") }
                                     else -> append(name)
                                 }
                             }, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium,
                             color = if (m.unread) p.text else p.body,
                             fontWeight = if (m.unread) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (m.starred) { Spacer(Modifier.width(Space.xs)); Icon(Lucide.StarFilled, "Starred", Modifier.size(13.dp), tint = Favorite) }
                    }
                    Spacer(Modifier.width(Space.sm))
                    if (m.unread) { Box(Modifier.size(7.dp).clip(CircleShape).background(p.seal)); Spacer(Modifier.width(7.dp)) }
                    Text(whenShort(m.date), style = MaterialTheme.typography.labelSmall, fontWeight = if (m.unread) FontWeight.SemiBold else FontWeight.Medium,
                         color = if (m.unread) p.text else p.muted)
                }
                Text(buildAnnotatedString {
                         withStyle(SpanStyle(color = if (m.unread) p.text else p.body, fontWeight = if (m.unread) FontWeight.SemiBold else FontWeight.Normal)) { append(m.subject) }
                         if (m.preview.isNotBlank()) withStyle(SpanStyle(color = p.muted)) { append(" — ${m.preview}") }
                     }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                if (m.attachments.isNotEmpty() && (!m.remote || m.bodyLoaded)) {
                    Row(Modifier.padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Lucide.Paperclip, null, Modifier.size(13.dp), tint = p.muted)
                        Spacer(Modifier.width(Space.xs))
                        Text(if (m.attachments.size == 1) m.attachments[0].name else "${m.attachments.size} files",
                             style = MaterialTheme.typography.bodySmall, color = p.muted)
                    }
                }
            }
        }
        HorizontalDivider(color = p.outline)
    }
}

// ─── Reader ──────────────────────────────────────────────────────────────────

/**
 * The open envelope: its tint settles in from the top edge when a message opens (a fade with reduced motion), and
 * its address window says whose keys this copy is sealed for and how. Wording matches web/src/ui/Reader.tsx.
 */
@Composable
private fun EnvelopeHeader(m: Message, mine: List<String>, outgoing: Boolean, e2e: Boolean) {
    val p = Palette
    val reduced = reducedMotion()
    val settle = remember(m.id) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(m.id) { settle.animateTo(1f, androidx.compose.animation.core.tween(if (reduced) 150 else 600)) }
    val sealedFor = if (outgoing) m.from.email
        else m.to.firstOrNull { t -> mine.any { it.equals(t.email, true) } }?.email ?: m.to.firstOrNull()?.email ?: m.from.email
    val text = buildAnnotatedString {
        fun b(s: String) = withStyle(SpanStyle(color = p.text, fontWeight = FontWeight.SemiBold)) { append(s) }
        when {
            outgoing && e2e -> { append("Sealed for "); b(m.to.joinToString { it.email }); append(" · end-to-end, post-quantum keys") }
            outgoing -> { append("Your copy sealed for "); b(sealedFor); append(" · sent over TLS to an address outside VaultSpec") }
            e2e -> { append("Sealed for "); b(sealedFor); append(" · end-to-end, post-quantum keys · opened on this phone") }
            else -> { append("Sealed for "); b(sealedFor); append(" when it arrived · post-quantum key · opened on this phone") }
        }
    }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .securityTint(p.tint, strength = { if (reduced) 0.7f * settle.value else 0.7f }, reveal = { if (reduced) 1f else settle.value })
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = Space.lg, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(if (e2e) p.seal else p.muted), contentAlignment = Alignment.Center) {
                Icon(if (e2e) Lucide.Lock else Lucide.Check, null, Modifier.size(11.dp), tint = p.background)
            }
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = p.muted)
        }
        HorizontalDivider(color = p.outline)
    }
}

/** Android's "Remove animations" setting: motion becomes short fades. */
@Composable
fun reducedMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

class ReaderActions(
    val archive: (Message) -> Unit, val spam: (Message) -> Unit, val delete: (Message) -> Unit, val star: (Message) -> Unit,
    val markUnread: (Message) -> Unit, val move: (Message, String, Boolean) -> Unit, val reply: (Message) -> Unit,
    val saveFile: (Message, Attachment) -> Unit = { _, _ -> },
    val toFolder: (Message, Folder) -> Unit = { _, _ -> },
    val deleteForever: (Message) -> Unit = {},
    val later: (String) -> Unit = {},
    val replyAll: (Message) -> Unit = {},
    val forward: (Message) -> Unit = {},
    val editDraft: (Message) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Reader(box: MailboxState, m: Message, actions: ReaderActions, onBack: (() -> Unit)?, notDownloaded: Boolean = false) {
    val p = Palette
    val placed = box.placement(m)
    val section = box.section(placed.sectionId)
    var moving by remember(m.id) { mutableStateOf(false) }

    val outgoing = m.folder == "sent" || m.folder == "drafts"
    val e2e = if (outgoing) m.to.isNotEmpty() && m.to.all { isVaultSpec(it.email) } else m.e2e

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.tourTarget("env")) { EnvelopeHeader(m, box.mine, outgoing, e2e) }
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Space.sm), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onBack) { Icon(Lucide.ArrowLeft, "Back to the list", tint = p.text) }
            // The same choices per folder as the web's reader
            when (m.folder) {
                "spam" -> ToolPill(Lucide.Inbox, "Not spam") { actions.toFolder(m, Folder.INBOX) }
                "archive" -> ToolPill(Lucide.Inbox, "Move to inbox") { actions.toFolder(m, Folder.INBOX) }
                "trash" -> {
                    ToolPill(Lucide.RotateCcw, "Restore") { actions.toFolder(m, if (m.kind == "sent") Folder.SENT else Folder.INBOX) }
                    Spacer(Modifier.width(Space.sm))
                    ToolPill(Lucide.Trash2, "Delete forever", danger = true) { actions.deleteForever(m) }
                }
                "drafts" -> ToolPill(Lucide.PenLine, "Edit draft") { if (!m.remote || m.bodyLoaded) actions.editDraft(m) }
            }
            Spacer(Modifier.weight(1f))
            if (m.folder == "inbox") {
                ToolButton(Lucide.Archive, "Archive") { actions.archive(m) }
                ToolButton(Lucide.OctagonAlert, "Spam") { actions.spam(m) }
            }
            if (m.folder != "trash") ToolButton(Lucide.Trash2, "Delete") { actions.delete(m) }
            if (m.folder != "drafts" && m.folder != "trash") ToolButton(Lucide.MailOpen, "Mark as unread") { actions.markUnread(m) }
            ToolButton(if (m.starred) Lucide.StarFilled else Lucide.Star, if (m.starred) "Remove star" else "Star", tint = if (m.starred) Favorite else null) { actions.star(m) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.xl).padding(bottom = 120.dp).widthIn(max = 720.dp)) {
            Text(m.subject, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Space.sm).semantics { heading() })
            if (m.folder == "inbox" && section != null) {
                Row(Modifier.padding(top = Space.md).heightIn(min = 40.dp).clip(Pill).background(p.raised).border(1.dp, p.outline, Pill)
                        .clickable(role = Role.Button, onClickLabel = "Move to another section") { moving = true }
                        .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionMark(section, 18.dp)
                    Spacer(Modifier.width(Space.sm))
                    Text(section.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(Space.xs))
                    Icon(Lucide.ChevronDown, null, Modifier.size(16.dp), tint = p.muted)
                }
            }
            Row(Modifier.padding(top = Space.xl)) {
                Avatar(m.from.name, m.from.email, 44.dp)
                Spacer(Modifier.width(Space.md))
                Column(Modifier.weight(1f)) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(m.from.name.ifEmpty { m.from.email }) }
                        if (m.from.name.isNotEmpty()) withStyle(SpanStyle(color = p.muted)) { append("  ${m.from.email}") }
                    }, style = MaterialTheme.typography.bodyMedium)
                    Text("To ${m.to.joinToString { it.name.ifEmpty { it.email } }}" +
                         (if (m.cc.isNotEmpty()) " · Cc ${m.cc.joinToString { it.name.ifEmpty { it.email } }}" else "") + " · ${whenLong(m.date)}", style = MaterialTheme.typography.bodySmall,
                         color = p.muted, modifier = Modifier.padding(top = 2.dp))
                }
            }
            SenderNotes(m)
            when {
                m.remote && !m.bodyLoaded -> Column(Modifier.padding(top = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    for (para in m.body) Text(para, style = MaterialTheme.typography.bodyLarge, color = p.muted)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (notDownloaded) Icon(Lucide.CloudOff, null, Modifier.size(14.dp), tint = p.muted)
                        else CircularProgressIndicator(Modifier.size(14.dp), color = p.muted, strokeWidth = 2.dp)
                        Spacer(Modifier.width(Space.sm))
                        Text(if (notDownloaded) "Not on this phone yet. It opens when you're back online." else "Decrypting on this phone…",
                             style = MaterialTheme.typography.bodySmall, color = p.muted)
                    }
                }
                m.html != null -> HtmlBody(m.id, m.html, m.from.email)
                else -> Column(Modifier.padding(top = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.lg)) {
                    for (para in m.body) Text(para, style = MaterialTheme.typography.bodyLarge, color = p.body)
                }
            }
            if (m.receipt.isNotEmpty()) Receipt(m.receipt)
            if (m.attachments.isNotEmpty()) {
                Column(Modifier.padding(top = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    for (a in m.attachments) {
                        val canSave = a.index >= 0
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.small)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(Radius.small))
                                .then(if (canSave) Modifier.clickable(role = Role.Button, onClickLabel = "Save ${a.name}") { actions.saveFile(m, a) } else Modifier)
                                .padding(Space.md).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(Radius.small)).background(p.raised), contentAlignment = Alignment.Center) {
                                Icon(Lucide.FileText, null, Modifier.size(18.dp), tint = p.muted)
                            }
                            Spacer(Modifier.width(Space.md))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (canSave) "${a.size} · decrypted on this phone" else "${a.size} · encrypted", style = MaterialTheme.typography.bodySmall, color = p.muted)
                            }
                            if (canSave) Icon(Lucide.Download, null, Modifier.size(18.dp), tint = p.muted)
                        }
                    }
                }
            }
            if (m.folder == "inbox" && section != null) Box(Modifier.tourTarget("why")) { WhyHere(section, placed) { moving = true } }
            if (m.folder == "inbox" || m.folder == "archive" || m.folder == "sent") FlowRow(Modifier.padding(top = Space.xl),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                PrimaryButton(if (m.folder == "sent") "Write again" else "Reply", Lucide.Reply, { actions.reply(m) })
                val others = (m.to + m.cc).count { p -> box.mine.none { it.equals(p.email, true) } }
                if (m.folder != "sent" && others > 0) SecondaryButton("Reply all", Lucide.ReplyAll, { actions.replyAll(m) })
                if (!m.remote || m.bodyLoaded) SecondaryButton("Forward", Lucide.Forward, { actions.forward(m) })
            }
        }
    }

    if (moving) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet({ moving = false }, sheetState = sheet, containerColor = p.surface) {
            MoveSheet(box, m, placed.sectionId) { id, always -> moving = false; if (id != placed.sectionId || always) actions.move(m, id, always) }
        }
    }
}

private val VAULTSPEC = Regex("@(vaultspecmail\\.com|vaultspec\\.me)$", RegexOption.IGNORE_CASE)
private fun isVaultSpec(email: String) = VAULTSPEC.containsMatchIn(email)
internal fun isVaultSpecAddress(email: String) = VAULTSPEC.containsMatchIn(email.trim())

/** Delivery failures and sender checks, the same notes the web shows. */
@Composable
private fun SenderNotes(m: Message) {
    val p = Palette
    val domain = m.from.email.substringAfter('@')
    m.bounce?.let { b ->
        Note(Lucide.Undo2, danger = false, buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(if (b.permanent) "Not delivered" else "Delivery delayed") }
            if (b.recipients.isNotEmpty()) append(" to ${b.recipients.joinToString()}")
            if (b.status != null) withStyle(SpanStyle(color = p.muted)) { append(" · code ${b.status}") }
        })
    }
    val a = m.auth ?: return
    when {
        a.spoofedVaultSpec -> Note(Lucide.ShieldAlert, danger = true, buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Fake sender. ") }
            append("This claims to be from a VaultSpec address but came from outside VaultSpec. Don't reply or click its links.")
        })
        a.dmarc == "fail" -> Note(Lucide.ShieldAlert, danger = true, buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Sender not confirmed. ") }
            append("$domain says this message didn't come from them.")
        })
        a.spf == "fail" && a.dkim != "pass" -> Note(Lucide.ShieldAlert, danger = false,
            AnnotatedString("We couldn't confirm this came from $domain. Be careful with links and attachments."))
    }
}

@Composable
private fun Note(icon: ImageVector, danger: Boolean, text: AnnotatedString) {
    val p = Palette
    val shape = RoundedCornerShape(Radius.small)
    Row(Modifier.padding(top = Space.lg).fillMaxWidth().clip(shape)
            .background(if (danger) p.danger.copy(alpha = 0.12f) else p.surface)
            .border(1.dp, if (danger) p.danger.copy(alpha = 0.35f) else p.outline, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.size(16.dp).padding(top = 1.dp), tint = if (danger) p.danger else p.muted)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (danger) p.text else p.body)
    }
}

@Composable
private fun Receipt(rows: List<List<String>>) {
    val p = Palette
    Column(Modifier.padding(top = Space.xl).fillMaxWidth().clip(RoundedCornerShape(Radius.small)).border(1.dp, p.outline, RoundedCornerShape(Radius.small))) {
        rows.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider(color = p.outline)
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.md)) {
                Text(r.getOrElse(0) { "" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = p.muted)
                Text(r.getOrElse(1) { "" }, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

/** "In Transactional because…", with the way to fix it. The web's dashed card. */
@Composable
private fun WhyHere(section: Section, placed: Placement, onFix: () -> Unit) {
    val p = Palette
    val dashed = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    Row(
        Modifier.padding(top = Space.xl).fillMaxWidth()
            .drawBehind { drawRoundRect(p.strong, style = dashed, cornerRadius = CornerRadius(Radius.small.toPx())) }
            .padding(start = Space.lg, end = Space.xs, top = Space.xs, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionMark(section, 18.dp)
        Spacer(Modifier.width(Space.md))
        Text(buildAnnotatedString {
            append("In ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = p.text)) { append(section.name) }
            append(" because ${placed.reason}.")
        }, Modifier.weight(1f).padding(vertical = Space.sm), style = MaterialTheme.typography.bodySmall, color = p.muted)
        Box(Modifier.heightIn(min = 48.dp).clip(Pill).clickable(role = Role.Button, onClick = onFix).padding(horizontal = Space.md),
            contentAlignment = Alignment.Center) {
            Text("Not right?", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = p.accentText)
        }
    }
}

@Composable
private fun MoveSheet(box: MailboxState, m: Message, current: String, onPick: (String, Boolean) -> Unit) {
    val p = Palette
    var always by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = Space.lg).padding(bottom = Space.xl).navigationBarsPadding()) {
        Text("Move to section", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.sm, bottom = Space.sm).semantics { heading() })
        for (s in box.sections.filterNot { it.hidden }) {
            val on = s.id == current
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(Radius.small)).background(if (on) p.pressed else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onPick(s.id, always) }.semantics { selected = on }.padding(horizontal = Space.md),
                verticalAlignment = Alignment.CenterVertically) {
                SectionMark(s, 20.dp)
                Spacer(Modifier.width(Space.md))
                Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                if (on) Icon(Lucide.Check, "Current section", Modifier.size(18.dp), tint = p.text)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = Space.sm), color = p.outline)
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(Radius.small)).clickable(role = Role.Checkbox) { always = !always }
                .padding(horizontal = Space.xs, vertical = Space.sm), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(always, null, colors = CheckboxDefaults.colors(checkedColor = p.accent, checkmarkColor = p.onAccent, uncheckedColor = p.strong))
            Spacer(Modifier.width(Space.sm))
            Column {
                Text("Always for this sender", style = MaterialTheme.typography.bodyLarge)
                Text("Makes a rule for ${m.from.email}. You can change it in Sorting rules.", style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
        }
    }
}

@Composable
private fun ReaderEmpty() {
    Column(Modifier.fillMaxSize().padding(Space.xxl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Lucide.MailOpen, null, Modifier.size(28.dp), tint = Palette.muted)
        Spacer(Modifier.height(Space.md))
        Text("Pick a message to read", style = MaterialTheme.typography.titleMedium)
        Text("Your mail is sorted into sections on this device after it's decrypted, so the server never learns what's in Work or Transactional.",
             style = MaterialTheme.typography.bodyMedium, color = Palette.muted, modifier = Modifier.padding(top = Space.sm).width(360.dp),
             textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

// ─── Sorting rules ───────────────────────────────────────────────────────────

// ─── Parts ───────────────────────────────────────────────────────────────────

/** A section's icon in its own ink. Always shown beside the section's name, so screen readers skip it. */
@Composable
fun SectionMark(section: Section, size: androidx.compose.ui.unit.Dp = 18.dp) =
    Icon(Lucide.section(Sorter.iconOf(section)), null, Modifier.size(size), tint = section.ink())

@Composable
fun Avatar(name: String, email: String, size: androidx.compose.ui.unit.Dp) {
    val p = Palette
    Box(Modifier.size(size).clip(CircleShape).background(p.raised).border(1.dp, p.strong, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials(name, email), color = p.text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
             fontSize = MaterialTheme.typography.labelMedium.fontSize * (size.value / 40f))
    }
}

/** The one primary action: filled with ink, as on the web. */
@Composable
fun PrimaryButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, tall: Boolean = false, enabled: Boolean = true) {
    Row(
        modifier.heightIn(min = if (tall) 56.dp else 48.dp).alpha(if (enabled) 1f else 0.45f).clip(Pill).background(Palette.accent)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = if (tall) 22.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp), tint = Palette.onAccent); Spacer(Modifier.width(Space.sm)) }
        Text(label, color = Palette.onAccent, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Palette
    Row(modifier.heightIn(min = 48.dp).clip(Pill).background(p.raised).border(1.dp, p.outline, Pill).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp), tint = p.text); Spacer(Modifier.width(Space.sm)) }
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** A labelled action in the reader's toolbar, for the choices that need words (Not spam, Restore, Delete forever). */
@Composable
private fun ToolPill(icon: ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val p = Palette
    val ink = if (danger) p.danger else p.text
    Row(Modifier.heightIn(min = 40.dp).clip(Pill).border(1.dp, if (danger) p.danger.copy(alpha = 0.4f) else p.outline, Pill)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = ink)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, tint: Color? = null, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = label }) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint ?: Palette.muted)
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val p = Palette
    Box(Modifier.heightIn(min = 36.dp).clip(Pill).background(if (on) p.text else Color.Transparent)
            .then(if (on) Modifier else Modifier.border(1.dp, p.outline, Pill))
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = if (on) p.background else p.body)
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val p = Palette
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Pill).background(p.surface).border(1.dp, p.outline, Pill).padding(horizontal = Space.lg),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.Search, null, Modifier.size(18.dp), tint = p.muted)
        Spacer(Modifier.width(Space.md))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = p.faint)
            BasicTextField(value, onChange, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.text),
                           cursorBrush = SolidColor(p.accentText), modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder })
        }
        if (value.isNotEmpty()) IconButton({ onChange("") }) { Icon(Lucide.X, "Clear search", Modifier.size(16.dp), tint = p.muted) }
    }
}

// ─── Dates (the web's when(), web/src/ui/bits.tsx) ───────────────────────────

private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.UK)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
private val LONG = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.UK)

fun whenShort(epoch: Long, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
    val t = Instant.ofEpochMilli(epoch).atZone(zone)
    val days = java.time.temporal.ChronoUnit.DAYS.between(t.toLocalDate(), today)
    return when {
        days <= 0L -> TIME.format(t)
        days == 1L -> "Yesterday"
        days < 7L -> WEEKDAY.format(t)
        else -> DAY_MONTH.format(t)
    }
}

fun whenLong(epoch: Long, zone: ZoneId = ZoneId.systemDefault()): String = LONG.format(Instant.ofEpochMilli(epoch).atZone(zone))
