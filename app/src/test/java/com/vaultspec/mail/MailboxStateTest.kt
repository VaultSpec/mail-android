package com.vaultspec.mail

import com.vaultspec.mail.data.Message
import com.vaultspec.mail.data.SampleMail
import com.vaultspec.mail.sort.Person
import com.vaultspec.mail.sort.Rule
import com.vaultspec.mail.sort.Section
import com.vaultspec.mail.ui.MailboxState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The section and rule edits do what the web's store does, and every one reaches the account's settings. */
class MailboxStateTest {
    private val ravi = Person("Ravi", "ravi@acme.in")
    private fun box(vararg m: Message, rules: List<Rule> = emptyList()) =
        MailboxState(SampleMail.Inbox(Person("Me", "me@vaultspecmail.com"), emptyList(), rules, m.toList()), live = true)
    private fun msg(id: String, from: Person = ravi, folder: String = "inbox", override: String? = null) =
        Message(id, from, subject = "Hello $id", folder = folder, sectionOverride = override, date = id.hashCode().toLong())

    @Test fun alwaysForThisSenderMakesARuleAndBringsMailOutOfSpam() {
        val b = box(msg("a", override = "updates"), msg("b", folder = "spam"), msg("c", Person("X", "x@other.in")))
        var saves = 0; val states = mutableListOf<String>()
        b.onSettings = { saves++ }; b.onState = { states += it.id }
        b.move(b.messages.first { it.id == "a" }, "work", always = true)
        assertEquals(1, saves)
        assertEquals("sender", b.rules.first().kind)
        assertEquals("ravi@acme.in", b.rules.first().value)
        assertNull(b.messages.first { it.id == "a" }.sectionOverride)
        assertEquals("inbox", b.messages.first { it.id == "b" }.folder)
        assertEquals("work", b.placement(b.messages.first { it.id == "b" }).sectionId)
        assertEquals(setOf("a", "b"), states.toSet())
    }

    @Test fun movingOneMessageOutOfSpamPutsItInTheInbox() {
        val b = box(msg("a", folder = "spam"))
        b.move(b.messages.first(), "primary", always = false)
        assertEquals("inbox", b.messages.first().folder)
        assertEquals("primary", b.messages.first().sectionOverride)
    }

    @Test fun deletingASectionDropsItsRulesAndHandMoves() {
        val trips = Section("s1", "Travel", "#4f7bff", "plane", "", builtin = false, hidden = false)
        val b = box(msg("a", override = "s1"), rules = listOf(Rule("r1", "domain", "air.in", "s1", "you", true), Rule("r2", "domain", "acme.in", "work", "you", true)))
        b.addSection(trips)
        b.deleteSection("s1")
        assertTrue(b.sections.none { it.id == "s1" })
        assertEquals(listOf("r2"), b.rules.map { it.id })
        assertNull(b.messages.first().sectionOverride)
    }

    @Test fun builtInSectionsCantBeDeleted() {
        val b = box()
        b.deleteSection("work")
        assertTrue(b.sections.any { it.id == "work" })
    }

    @Test fun rulesMoveWithinTheirGroup() {
        val b = box(rules = listOf(
            Rule("y1", "sender", "a@a.in", "work", "you", true), Rule("y2", "sender", "b@b.in", "work", "you", true),
            Rule("d1", "domain", "x.com", "social", "default", true),
        ))
        b.reorderRule("y2", -1)
        assertEquals(listOf("y2", "y1", "d1"), b.rules.map { it.id })
        b.reorderRule("y1", 1) // already last of yours: the built-in rule isn't swapped in
        assertEquals(listOf("y2", "y1", "d1"), b.rules.map { it.id })
    }

    @Test fun turningARuleOffStopsIt() {
        val b = box(msg("a"), rules = listOf(Rule("r", "sender", "ravi@acme.in", "work", "you", true)))
        assertEquals("work", b.placement(b.messages.first()).sectionId)
        b.updateRule("r") { it.copy(enabled = false) }
        assertTrue(b.placement(b.messages.first()).sectionId != "work")
    }
}
