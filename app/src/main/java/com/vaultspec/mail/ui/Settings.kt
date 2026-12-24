package com.vaultspec.mail.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vaultspec.mail.data.MailSession
import com.vaultspec.mail.data.StoredAddress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.vaultspec.account.AccountException
import me.vaultspec.account.NameStatus

typealias AccountInfo = MailSession.AccountInfo

/** What Settings can do: the signed-in account through [MailSession], or the sample's account in memory. */
interface AccountOps {
    val sample: Boolean
    suspend fun accountNow(): AccountInfo
    suspend fun checkName(name: String): NameStatus
    suspend fun addAddress(name: String, domain: String): List<StoredAddress>
    suspend fun setMainAddress(id: String): List<StoredAddress>
    suspend fun turnOffAddress(id: String): List<StoredAddress>
    suspend fun changePassword(current: String, new: String)
    suspend fun setRecoveryEmail(password: String, email: String)
    suspend fun verifyRecoveryEmail(code: String): AccountInfo
}

/** The signed-in account. [onAddresses] keeps the mailbox's own addresses (From, reply all) in step. */
class LiveAccount(private val s: MailSession, private val onAddresses: (List<String>) -> Unit) : AccountOps {
    override val sample = false
    private fun <T> after(v: T): T { onAddresses(s.addresses); return v }
    override suspend fun accountNow() = after(s.accountNow())
    override suspend fun checkName(name: String) = s.checkName(name)
    override suspend fun addAddress(name: String, domain: String) = after(s.addAddress(name, domain))
    override suspend fun setMainAddress(id: String) = after(s.setMainAddress(id))
    override suspend fun turnOffAddress(id: String) = after(s.turnOffAddress(id))
    override suspend fun changePassword(current: String, new: String) = s.changePassword(current, new)
    override suspend fun setRecoveryEmail(password: String, email: String) = s.setRecoveryEmail(password, email)
    override suspend fun verifyRecoveryEmail(code: String) = after(s.verifyRecoveryEmail(code))
}

/** The free plan: the username on both domains, plus this many aliases with another name. */
private const val FREE_EXTRA_ALIASES = 1

/** The sample mailbox's account, as on the web: everything stays in memory and nothing reaches VaultSpec. */
class SampleAccount : AccountOps {
    override val sample = true
    private var n = 0
    private fun id() = "sample-${++n}"
    private var addresses = listOf(StoredAddress(id(), "asha@vaultspecmail.com", true, true), StoredAddress(id(), "asha@vaultspec.me", true, false))
    private val taken = setOf("ananya", "karthik", "priya", "papa", "meera", "rohan", "support", "admin")
    private fun info() = AccountInfo("asha", addresses, null, false)
    private suspend fun wait() = delay(250)

    override suspend fun accountNow(): AccountInfo { wait(); return info() }
    override suspend fun checkName(name: String): NameStatus {
        val n = name.trim().lowercase()
        if (!Regex("^[a-z0-9][a-z0-9._-]{2,29}$").matches(n)) return NameStatus.Unavailable("bad_character")
        return if (n in taken) NameStatus.Taken else NameStatus.Available(n)
    }
    override suspend fun addAddress(name: String, domain: String): List<StoredAddress> {
        wait()
        val address = "${name.trim().lowercase()}@$domain"
        val existing = addresses.firstOrNull { it.address == address }
        if (existing == null && !address.startsWith("asha@") &&
            addresses.count { it.active && !it.address.startsWith("asha@") } >= FREE_EXTRA_ALIASES) throw Exception("Your plan includes one alias with another name.")
        addresses = if (existing != null) addresses.map { if (it == existing) it.copy(active = true) else it } else addresses + StoredAddress(id(), address, true, false)
        return addresses
    }
    override suspend fun setMainAddress(id: String): List<StoredAddress> { wait(); addresses = addresses.map { it.copy(main = it.id == id) }; return addresses }
    override suspend fun turnOffAddress(id: String): List<StoredAddress> { wait(); addresses = addresses.map { if (it.id == id) it.copy(active = false) else it }; return addresses }
    override suspend fun changePassword(current: String, new: String) { wait(); throw Exception("The sample account has no password. Sign in to change yours.") }
    override suspend fun setRecoveryEmail(password: String, email: String) { wait(); throw Exception("The sample account sends no email. Sign in to add a recovery email.") }
    override suspend fun verifyRecoveryEmail(code: String): AccountInfo { wait(); return info() }
}

private fun said(e: Throwable): String = when (e) {
    is AccountException.WrongPassword -> "Wrong password."
    else -> e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Try again."
}

private val TABS = listOf("Account", "Addresses", "Domains", "Appearance", "Security")

/** Settings: the VaultSpec account (shared with Pass and Drive), addresses, domains, appearance and security, as on the web. */
@Composable
fun SettingsScreen(ops: AccountOps, tab: Int, onTab: (Int) -> Unit, onMenu: (() -> Unit)?, notify: (String) -> Unit, onTour: () -> Unit = {}) {
    val p = Palette
    var account by remember(ops) { mutableStateOf<AccountInfo?>(null) }
    var error by remember(ops) { mutableStateOf<String?>(null) }
    LaunchedEffect(ops) {
        try { account = ops.accountNow() } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = said(e) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Space.lg, end = Space.lg, top = Space.sm, bottom = 64.dp)) {
        Column(Modifier.widthIn(max = 720.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                if (onMenu != null) IconButton(onMenu, Modifier.offset(x = (-12).dp)) { Icon(Lucide.Menu, "Sections and folders", tint = p.text) }
                Text("Settings", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                if (ops.sample) Tag("Sample account")
            }
            Text("Your VaultSpec account is the same in Mail, Pass and Drive. Changes here apply to all of them.",
                 style = MaterialTheme.typography.bodyMedium, color = p.muted)
            Tabs(tab, onTab)
            val a = account
            when {
                tab == 2 -> Domains()
                tab == 3 -> AppearanceTab(onTour)
                a == null -> Text(error ?: "Loading your account…", style = MaterialTheme.typography.bodyMedium, color = if (error != null) p.danger else p.muted)
                tab == 0 -> AccountTab(a, ops, { account = it }, notify)
                tab == 1 -> AddressesTab(a, ops, { account = AccountInfo(a.username, it, a.recoveryEmail, a.twoFactor) }, notify)
                else -> SecurityTab(a, ops, notify)
            }
        }
    }
}

/** Text tabs with an ink underline, scrolling sideways on a narrow phone (the web's .tabs). */
@Composable
private fun Tabs(tab: Int, onTab: (Int) -> Unit) {
    val p = Palette
    Column(Modifier.padding(top = Space.lg, bottom = Space.lg)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            for ((i, label) in TABS.withIndex()) {
                val on = tab == i
                Column(Modifier.heightIn(min = 44.dp).clickable(role = Role.Tab) { onTab(i) }.semantics { selected = on },
                       verticalArrangement = Arrangement.Bottom) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) p.text else p.muted,
                         fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, modifier = Modifier.padding(bottom = 10.dp))
                    Box(Modifier.height(2.dp).fillMaxWidth().background(if (on) p.text else Color.Transparent))
                }
            }
        }
        HorizontalDivider(color = p.outline)
    }
}

// ─── Pieces ──────────────────────────────────────────────────────────────────

@Composable
private fun Group(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.padding(top = Space.md, bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = Palette.muted)
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
    }
    val shape = RoundedCornerShape(Radius.medium)
    Column(Modifier.fillMaxWidth().clip(shape).background(Palette.surface).border(1.dp, Palette.outline, shape), content = content)
    Spacer(Modifier.height(Space.lg))
}

/** One row of a group: what it is, a line of detail, and its value or actions. Rows after the first get a hairline. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Line(title: String, detail: String?, first: Boolean = false, off: Boolean = false, trailing: (@Composable () -> Unit)? = null,
                 below: (@Composable ColumnScope.() -> Unit)? = null) {
    val p = Palette
    if (!first) HorizontalDivider(color = p.outline)
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.md)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Column(Modifier.weight(1f).widthIn(min = 160.dp).semantics(mergeDescendants = true) {}) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (off) p.muted else p.text)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.muted, modifier = Modifier.padding(top = 2.dp))
            }
            if (trailing != null) Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(Space.sm),
                                      verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
        below?.invoke(this)
    }
}

@Composable
private fun Tag(text: String, on: Boolean = false) {
    val p = Palette
    Text(text, style = MaterialTheme.typography.labelSmall, color = if (on) p.success else p.body,
         modifier = Modifier.clip(RoundedCornerShape(Radius.small)).background(if (on) p.success.copy(alpha = 0.12f) else p.raised)
             .padding(horizontal = 8.dp, vertical = 3.dp))
}

/** A small secondary action inside a row. */
@Composable
private fun SmallButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val p = Palette
    val shape = RoundedCornerShape(Radius.small)
    Box(Modifier.heightIn(min = 40.dp).clip(shape).border(1.dp, p.strong, shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (enabled) p.text else p.faint)
    }
}

@Composable
private fun FieldLabel(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.body, modifier = Modifier.padding(top = Space.md, bottom = Space.sm))

@Composable
private fun Note(icon: ImageVector, text: String) {
    Row(Modifier.padding(bottom = Space.lg)) {
        Icon(icon, null, Modifier.size(14.dp).padding(top = 2.dp), tint = Palette.muted)
        Spacer(Modifier.width(Space.sm))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.muted)
    }
}

private fun local(address: String) = address.substringBeforeLast('@')
private fun domainOf(address: String) = address.substringAfterLast('@')

// ─── Account ─────────────────────────────────────────────────────────────────

@Composable
private fun AccountTab(a: AccountInfo, ops: AccountOps, setAccount: (AccountInfo) -> Unit, notify: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf("idle") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun run(block: suspend () -> Unit) = scope.launch {
        busy = true; error = null
        try { block() } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = said(e) } finally { busy = false }
    }

    Group("Account", Lucide.User) {
        Line("Username", "Chosen once; it can't be changed or used by anyone else.", first = true) { Text(a.username ?: "Not chosen yet", style = MaterialTheme.typography.bodyMedium) }
        Line("Main address", "Mail you write is sent from it unless you pick another. Change it in Addresses.") {
            Text(a.addresses.firstOrNull { it.main }?.address ?: "—", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Group("Getting back in", Lucide.KeyRound) {
        Line("Recovery key", "Shown once when you made your account. With it you can choose a new password if you forget yours; VaultSpec never sees it.", first = true)
        val rec = a.recoveryEmail
        Line("Recovery email", rec?.let { "${it.first} · ${if (it.second) "confirmed" else "not confirmed yet"}" }
                 ?: "None. With one, using your recovery key also needs a code sent there.",
             trailing = if (step == "idle") ({ SmallButton(if (rec == null) "Add" else "Change") { step = "email"; error = null } }) else null) {
            when (step) {
                "email" -> {
                    FieldLabel("Email address outside VaultSpec")
                    Input(email, { email = it }, type = KeyboardType.Email, label = "Email address outside VaultSpec")
                    FieldLabel("Your password")
                    Input(password, { password = it }, secret = true, label = "Your password")
                    ErrorText(error)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        PrimaryButton("Send code", null, { run { ops.setRecoveryEmail(password, email.trim()); password = ""; step = "code" } },
                                      enabled = !busy && email.contains('@') && password.isNotEmpty())
                        SecondaryButton("Cancel", null, { step = "idle"; error = null })
                    }
                }
                "code" -> {
                    FieldLabel("Code sent to $email")
                    Input(code, { code = it }, type = KeyboardType.Number, label = "Code sent to $email")
                    ErrorText(error)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        PrimaryButton("Confirm", null, { run { setAccount(ops.verifyRecoveryEmail(code.trim())); code = ""; step = "idle"; notify("Recovery email confirmed") } },
                                      enabled = !busy && code.isNotBlank())
                        SecondaryButton("Cancel", null, { step = "idle"; error = null })
                    }
                }
            }
        }
        Line("Emails from VaultSpec", "Notices about your account, like a new sign-in or a password change, go to your main address and your recovery email. Codes for getting back in go only to your recovery email, because you can't open your inbox when you're locked out.")
    }
}

// ─── Addresses ───────────────────────────────────────────────────────────────

@Composable
private fun AddressesTab(a: AccountInfo, ops: AccountOps, setAddresses: (List<StoredAddress>) -> Unit, notify: (String) -> Unit) {
    val p = Palette
    val scope = rememberCoroutineScope()
    val username = (a.username ?: "").lowercase()
    fun own(x: StoredAddress) = local(x.address).lowercase() == username
    fun required(x: StoredAddress) = x.main || (own(x) && x.address.endsWith("@vaultspecmail.com"))
    val used = a.addresses.count { it.active && !own(it) }
    val sorted = a.addresses.sortedWith(compareByDescending<StoredAddress> { it.main }.thenByDescending { it.active }
        .thenBy { if (own(it)) 0 else 1 }.thenBy { it.address })
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun act(call: suspend () -> List<StoredAddress>, done: String) = scope.launch {
        busy = true; error = null
        try { setAddresses(call()); notify(done) } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = said(e) } finally { busy = false }
    }

    Group("Your addresses", Lucide.AtSign) {
        for ((i, x) in sorted.withIndex()) {
            Line(x.address, when {
                     x.main -> "Main address"
                     !x.active -> "Off. Mail to it is refused; the name stays yours."
                     own(x) -> "Your username on the other domain"
                     else -> "Alias"
                 }, first = i == 0, off = !x.active) {
                when {
                    x.main -> Tag("Main")
                    x.active -> {
                        SmallButton("Make main", !busy) { act({ ops.setMainAddress(x.id) }, "${x.address} is your main address") }
                        if (!required(x)) SmallButton("Turn off", !busy) { act({ ops.turnOffAddress(x.id) }, "${x.address} is off") }
                    }
                    else -> SmallButton("Turn on", !busy) { act({ ops.addAddress(local(x.address), domainOf(x.address)) }, "${x.address} is on again") }
                }
            }
        }
        if (error != null) Box(Modifier.padding(horizontal = Space.lg)) { ErrorText(error) }
        HorizontalDivider(color = p.outline)
        AddAlias(ops, used) { list, address -> setAddresses(list); notify("$address is ready") }
    }
    Note(Lucide.ShieldCheck, "Each address gets its own post-quantum keys, made on this phone the moment it's added. Mail to an address is accepted once its keys exist.")
}

@Composable
private fun AddAlias(ops: AccountOps, used: Int, onAdded: (List<StoredAddress>, String) -> Unit) {
    val p = Palette
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf("vaultspec.me") }
    var status by remember { mutableStateOf<NameStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val full = used >= FREE_EXTRA_ALIASES

    LaunchedEffect(name) {
        status = null
        val n = name.trim()
        if (n.length < 3) return@LaunchedEffect
        delay(350)
        status = runCatching { ops.checkName(n) }.getOrNull()
    }
    val hint: Pair<Boolean, String>? = when (val s = status) {
        null -> null
        is NameStatus.Available -> true to "${s.name}@$domain is free"
        NameStatus.Taken -> false to "That name is taken."
        is NameStatus.Unavailable -> false to if (s.problem == "reserved") "That name is reserved." else "That name can't be used."
    }

    Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$used of $FREE_EXTRA_ALIASES alias with another name used on the free plan", Modifier.weight(1f),
                 style = MaterialTheme.typography.bodySmall, color = p.muted)
            if (!open) { Spacer(Modifier.width(Space.sm)); SmallButton("Add an alias", !full) { open = true } }
        }
        if (full && !open) Hint("Turn your alias off to add a different one. Paid plans include more aliases and your own domain.")
        if (open) {
            FieldLabel("Alias name")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Input(name, { name = it.lowercase() }, placeholder = "shop.asha", autofocus = true, label = "Alias name") }
                Text("@", Modifier.padding(horizontal = Space.sm), style = MaterialTheme.typography.bodyLarge, color = p.muted)
                DomainPicker(domain) { domain = it }
            }
            if (hint != null) Hint(hint.second, color = if (hint.first) p.success else p.danger, live = true)
            Hint("Once added, the name is yours for good, even if you turn the alias off.")
            ErrorText(error)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                PrimaryButton("Add alias", null, {
                    scope.launch {
                        busy = true; error = null
                        try { val n = name.trim(); onAdded(ops.addAddress(n, domain), "$n@$domain"); name = ""; open = false }
                        catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = said(e) }
                        finally { busy = false }
                    }
                }, enabled = !busy && status is NameStatus.Available)
                SecondaryButton("Cancel", null, { open = false; error = null })
            }
        }
    }
}

// ─── Domains ─────────────────────────────────────────────────────────────────

@Composable
private fun Domains() {
    Group("Your own domain", Lucide.Globe) {
        Line("Mail at a domain you own, like you@yourname.com",
             "Comes with paid and Business plans. You add the domain here, copy a few DNS records to where it's registered, and VaultSpec checks each one before any mail is accepted.",
             first = true) { Tag("Paid plans") }
    }
}

// ─── Appearance ──────────────────────────────────────────────────────────────

@Composable
private fun AppearanceTab(onTour: () -> Unit) {
    val p = Palette
    val context = LocalContext.current
    val mode = Appearance.mode(context).value
    Group("Appearance", Lucide.Sun) {
        for ((i, choice) in listOf(Triple(Appearance.SYSTEM, "Same as Android", "Light by day, dark at night, as your phone is set"),
                                   Triple(Appearance.LIGHT, "Light", "Paper and navy ink"),
                                   Triple(Appearance.DARK, "Dark", "Navy paper, for low light")).withIndex()) {
            val (value, title, detail) = choice
            val on = mode == value
            if (i > 0) HorizontalDivider(color = p.outline)
            Row(Modifier.fillMaxWidth().background(if (on) p.raised else Color.Transparent)
                    .clickable(role = Role.RadioButton) { Appearance.set(context, value) }.semantics(mergeDescendants = true) { selected = on }
                    .padding(horizontal = Space.lg, vertical = Space.md), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = p.muted, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).border(1.5.dp, if (on) p.text else p.strong, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.text))
                }
            }
        }
    }
    Group("Getting around", Lucide.Compass) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onTour).semantics(mergeDescendants = true) {}
                .padding(horizontal = Space.lg, vertical = Space.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show the tour again", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("A short look at sections, sealed mail, the envelope header and sorting", style = MaterialTheme.typography.bodySmall,
                     color = p.muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

// ─── Security ────────────────────────────────────────────────────────────────

@Composable
private fun SecurityTab(a: AccountInfo, ops: AccountOps, notify: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val short = next.isNotEmpty() && next.length < 10
    val mismatch = again.isNotEmpty() && again != next

    Group("Password", Lucide.LockKeyhole) {
        Line("Change your password", "Your mail and keys stay as they are. Every other device is signed out and needs the new password.", first = true,
             trailing = if (!open) ({ SmallButton("Change") { open = true } }) else null) {
            if (open) {
                FieldLabel("Current password")
                Input(current, { current = it }, secret = true, label = "Current password")
                FieldLabel("New password")
                Input(next, { next = it }, secret = true, newPassword = true, label = "New password")
                if (short) Hint("Use at least 10 characters.", color = Palette.danger)
                FieldLabel("New password again")
                Input(again, { again = it }, secret = true, newPassword = true, label = "New password again")
                if (mismatch) Hint("The two don't match.", color = Palette.danger)
                ErrorText(error)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    PrimaryButton("Change password", null, {
                        scope.launch {
                            busy = true; error = null
                            try { ops.changePassword(current, next); current = ""; next = ""; again = ""; open = false; notify("Password changed. Other devices are signed out.") }
                            catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; error = said(e) }
                            finally { busy = false }
                        }
                    }, enabled = !busy && current.isNotEmpty() && next.length >= 10 && again == next)
                    SecondaryButton("Cancel", null, { open = false; error = null })
                }
            }
        }
    }
    Group("Two-step sign-in", Lucide.ShieldCheck) {
        Line(if (a.twoFactor) "On" else "Off",
             if (a.twoFactor) "Signing in asks for a code from your authenticator app."
             else "Turn it on in VaultSpec Pass or Authenticator: signing in will then also ask for a code from your phone.",
             first = true) { Tag(if (a.twoFactor) "On" else "Off", on = a.twoFactor) }
    }
}
