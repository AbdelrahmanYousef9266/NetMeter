package com.teckflame.netmeter.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * V0.96 UX-18 (OD-110 A): the privacy policy's address, in this one constant. It stays the placeholder until the policy
 * is published (the Play track's P3c); while it is, About & Privacy shows no "Privacy policy" row. The row opens the
 * address in the browser through an intent: NetLucid has no `INTERNET` permission and needs no `<queries>` entry.
 */
internal object PrivacyPolicy {
    /** The published address, for example `https://netlucid.teckflame.com/privacy`; the placeholder until P3c. */
    const val URL: String = "[POLICY URL]"

    /** The address when it is a published https address, otherwise null (the row is hidden). */
    fun publishedUrl(url: String = URL): String? = url.takeIf { it.startsWith("https://") }
}

/**
 * Opens [url] in the user's browser (V0.96 UX-18): an `ACTION_VIEW` intent, started directly, so no `<queries>`
 * entry is needed; with no browser, nothing happens. NetLucid itself makes no network request.
 */
internal fun Context.openInBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No app can open a web address: nothing to do.
    }
}
