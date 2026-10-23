package com.teckflame.netmeter.core.domain.model.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** TC-V096-008 (V0.96 UX-06, UX-07): the "What NetLucid checks" card and the privacy card, per screen. */
class UiHintsTest {
    @Test
    fun theCardIsExpandedOnTheFirstViewOnly() {
        val first = UiHints()
        assertTrue(first.checksCard(ChecksScreen.APP_SECURITY).expandedOnOpen)

        val second = first.afterOpening(ChecksScreen.APP_SECURITY)

        assertFalse(second.checksCard(ChecksScreen.APP_SECURITY).expandedOnOpen)
        assertEquals(ChecksCardChoice.SEEN, second.checksCard(ChecksScreen.APP_SECURITY))
    }

    @Test
    fun eachScreenIsRememberedOnItsOwn() {
        val hints = UiHints().afterOpening(ChecksScreen.SECURITY_ALERTS)

        assertTrue(hints.checksCard(ChecksScreen.PRIVACY_MONITOR).expandedOnOpen)
        assertTrue(hints.checksCard(ChecksScreen.NETWORK_SECURITY).expandedOnOpen)
        assertFalse(hints.checksCard(ChecksScreen.SECURITY_ALERTS).expandedOnOpen)
    }

    @Test
    fun theUsersChoiceIsKeptAndOpeningAgainDoesNotChangeIt() {
        val opened = UiHints().withChoice(ChecksScreen.NETWORK_SECURITY, expanded = true)
        val screen = ChecksScreen.NETWORK_SECURITY
        assertTrue(opened.afterOpening(screen).checksCard(screen).expandedOnOpen)

        val closed = opened.withChoice(ChecksScreen.NETWORK_SECURITY, expanded = false)
        assertEquals(ChecksCardChoice.COLLAPSED, closed.afterOpening(screen).checksCard(screen))
    }

    @Test
    fun thePrivacyCardIsFullUntilShownOnce() {
        assertFalse(UiHints().privacyCardSeen)
        assertTrue(UiHints().afterPrivacyCardShown().privacyCardSeen)
    }

    @Test
    fun everyScreenHasItsOwnStableKey() {
        assertEquals(ChecksScreen.entries.size, ChecksScreen.entries.map { it.key }.toSet().size)
    }
}
