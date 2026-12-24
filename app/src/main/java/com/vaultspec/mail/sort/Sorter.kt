package com.vaultspec.mail.sort

import kotlinx.serialization.Serializable

/**
 * On-device sorting: a port of vaultspec-mail web/src/sorter.ts. Runs after a message is decrypted, so the server
 * never learns a message's section. Order: a message you moved by hand, then your rules (top first), then the
 * built-in heuristics. spec/sorter-vectors.json (made from the web code) checks that both give the same answer.
 */
@Serializable
data class Section(
    val id: String,
    val name: String,
    /** "var(--text)" for Primary (the text colour), otherwise #rrggbb. Shared with the web app's settings. */
    val color: String,
    /** One of [Sorter.SECTION_ICONS]. Missing on sections saved before icons existed: use [Sorter.iconOf]. */
    val icon: String? = null,
    val description: String,
    val builtin: Boolean,
    val hidden: Boolean,
)

@Serializable
data class Rule(
    val id: String,
    /** sender, domain or subject */
    val kind: String,
    val value: String,
    val sectionId: String,
    /** you or default */
    val source: String,
    val enabled: Boolean,
)

@Serializable data class Person(val name: String = "", val email: String)

/** What the sorter reads from a decrypted message. */
data class Sortable(
    val from: Person,
    val subject: String,
    val listUnsubscribe: Boolean = false,
    val sectionOverride: String? = null,
)

data class Placement(val sectionId: String, val reason: String, val ruleId: String? = null)

object Sorter {
    const val TEXT_COLOR = "var(--text)"

    /** Colours offered for new sections, in the web app's order. */
    val PALETTE = listOf(TEXT_COLOR, "#4f7bff", "#34d399", "#22d3ee", "#ffb020", "#ff3d86", "#a3e635", "#ff6a45", "#c084fc", "#ffd23f", "#f472b6")

    /** Icons a section can have (stored names, kept from the old Lucide set; drawn with Phosphor), as on the web. The first six are the built-in sections' own. */
    val SECTION_ICONS = listOf("user", "briefcase", "receipt", "bell", "newspaper", "users", "tag", "plane", "house", "landmark", "shopping-bag",
                               "graduation-cap", "heart-pulse", "code", "car", "gamepad-2", "utensils", "star")

    private val BUILTIN_ICONS = mapOf("primary" to "user", "work" to "briefcase", "transactional" to "receipt", "updates" to "bell",
                                      "newsletters" to "newspaper", "social" to "users")

    /** A section's icon, with a fallback for sections saved before icons (or with one this version doesn't know). */
    fun iconOf(section: Section): String = section.icon?.takeIf { it in SECTION_ICONS } ?: BUILTIN_ICONS[section.id] ?: "tag"

    val DEFAULT_SECTIONS = listOf(
        Section("primary", "Primary", TEXT_COLOR, "user", "People you know and mail that needs you.", builtin = true, hidden = false),
        Section("work", "Work", "#4f7bff", "briefcase", "Colleagues, clients and the tools you work in.", builtin = true, hidden = false),
        Section("transactional", "Transactional", "#34d399", "receipt", "Receipts, orders, payments, bookings and sign-in codes.", builtin = true, hidden = false),
        Section("updates", "Updates", "#22d3ee", "bell", "Notifications and alerts from services you use.", builtin = true, hidden = false),
        Section("newsletters", "Newsletters", "#ffb020", "newspaper", "Mailing lists and newsletters you subscribed to.", builtin = true, hidden = false),
        Section("social", "Social", "#ff3d86", "users", "Social networks and community sites.", builtin = true, hidden = false),
    )

    fun domainOf(email: String) = email.substring(email.lastIndexOf('@') + 1).lowercase()

    private val VAULTSPEC_DOMAINS = listOf("vaultspecmail.com", "vaultspec.me")
    fun isVaultSpec(email: String) = domainOf(email) in VAULTSPEC_DOMAINS

    private val SOCIAL = listOf("linkedin.com", "instagram.com", "facebookmail.com", "x.com", "reddit.com", "discord.com")
    private val PAYMENT = listOf("razorpay.com", "stripe.com", "paypal.com", "paytm.com")
    private val TRANSACTIONAL_WORDS = Regex(
        """\b(receipt|invoice|order|shipped|delivered|payment|paid|booking|confirmed|statement|refund|otp|verification code|sign-in code|ticket)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val NOTIFY_LOCAL = Regex("""^(no-?reply|notifications?|alerts?|noreply|do-not-reply|updates?)\b""", RegexOption.IGNORE_CASE)

    private fun matches(rule: Rule, m: Sortable): Boolean {
        val v = rule.value.trim().lowercase()
        if (v.isEmpty()) return false
        return when (rule.kind) {
            "sender" -> m.from.email.lowercase() == v
            "domain" -> domainOf(m.from.email).let { it == v || it.endsWith(".$v") }
            else -> m.subject.lowercase().contains(v)
        }
    }

    fun ruleText(rule: Rule) = when (rule.kind) {
        "sender" -> "Mail from ${rule.value}"
        "domain" -> "Mail from anyone at ${rule.value}"
        else -> "Subject contains “${rule.value}”"
    }

    fun classify(m: Sortable, rules: List<Rule>, sections: List<Section>, contacts: List<String>): Placement {
        fun exists(id: String) = sections.any { it.id == id }
        m.sectionOverride?.let { if (exists(it)) return Placement(it, "you moved this message here") }

        for (r in rules) {
            if (!r.enabled || !exists(r.sectionId) || !matches(r, m)) continue
            val why = if (r.source == "you") "of a rule you made" else "of a built-in rule"
            return Placement(r.sectionId, "$why: ${ruleText(r).replaceFirst(Regex("^Mail"), "mail")}", r.id)
        }

        val d = domainOf(m.from.email)
        val local = m.from.email.substringBefore('@')
        return when {
            d in PAYMENT -> Placement("transactional", "it’s a receipt from a payment service")
            SOCIAL.any { d == it || d.endsWith(".$it") } -> Placement("social", "it’s from a social network")
            TRANSACTIONAL_WORDS.containsMatchIn(m.subject) && m.from.email !in contacts ->
                Placement("transactional", "it looks like an order, payment or booking")
            m.listUnsubscribe -> Placement("newsletters", "it’s from a mailing list you can unsubscribe from")
            NOTIFY_LOCAL.containsMatchIn(local) -> Placement("updates", "it’s an automatic notification")
            m.from.email in contacts -> Placement("primary", "the sender is in your contacts")
            else -> Placement("primary", "it’s from a person, not a service")
        }
    }

    /** A sender rule beats an older rule for the same sender; a new rule goes to the top so it wins. */
    fun addRule(rules: List<Rule>, rule: Rule): List<Rule> =
        listOf(rule) + rules.filterNot { it.kind == rule.kind && it.value.lowercase() == rule.value.lowercase() }
}
