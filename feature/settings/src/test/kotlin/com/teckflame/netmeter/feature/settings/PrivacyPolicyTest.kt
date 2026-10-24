package com.teckflame.netmeter.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TC-V096-010 (V0.96 UX-18, OD-110 A): the "Privacy policy" row is hidden while the address is the placeholder. */
class PrivacyPolicyTest {
    @Test
    fun theShippedAddressIsStillThePlaceholderSoTheRowIsHidden() {
        assertEquals("[POLICY URL]", PrivacyPolicy.URL)
        assertNull(PrivacyPolicy.publishedUrl())
    }

    @Test
    fun onlyAPublishedHttpsAddressShowsTheRow() {
        val published = "https://netlucid.teckflame.com/privacy"
        assertEquals(published, PrivacyPolicy.publishedUrl(published))
        assertNull(PrivacyPolicy.publishedUrl("http://netlucid.teckflame.com/privacy"))
        assertNull(PrivacyPolicy.publishedUrl(""))
    }
}
