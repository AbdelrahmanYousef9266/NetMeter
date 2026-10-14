package com.teckflame.netmeter.core.domain.model.baseline

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.Subject
import java.time.Instant
import java.time.LocalDate

/*
 * V0.9 stored state (schema 4, OD-093, OD-096; V0.9 Plan §6, fix 2): the baseline anchors and the digest's first-seen
 * times, with the pure rules for their lifetime. Nothing here reads a clock or storage; the scan applies the results
 * (V0.9 step 7), the screens read them (step 8).
 */

/** Why an anchor was written (OD-093). */
enum class AnchorReason {
    /** The first anchor of the app: records the signer known then; the day is the app's first stored day. */
    FIRST,

    /** "Reset what NetMeter learned for this app" (FR-BASELINE-004): the day is the reset day. */
    RESET,

    /** A new signer, both the stored and the new one known (V0.7 step 11e rule): the day is the scan day. */
    SIGNER,
}

/**
 * Where an app's baseline starts (FR-BASELINE-004): B-01 never uses a day before [day]. [signerDigest] is the signer
 * known when the anchor was written, null when unknown.
 */
data class BaselineAnchor(
    val packageName: String,
    val day: LocalDate,
    val signerDigest: String?,
    val reason: AnchorReason,
)

/**
 * The anchor lifetime (OD-093: "anchors follow the V0.7 mark-lifetime rules"; V0.9 Plan §2, §6).
 *
 * - **First sight:** an app without an anchor gets a [AnchorReason.FIRST] anchor on its first stored day (today when
 *   it has none yet), with the signer known now, so a later signer change can be recognised. Such an anchor never
 *   moves B-01's start: it is at or before the first stored day.
 * - **Signer change:** the anchor moves to [today] ([AnchorReason.SIGNER]) only when **both** the stored and the
 *   current signer are known and differ (the marks' rule of V0.7 step 11e). An unknown signer on either side changes
 *   nothing; a stored unknown signer is filled in when the current one is known, without moving the day.
 * - **Reinstall with the same signer:** nothing changes; the history continues.
 * - **Reset:** [reset] writes a [AnchorReason.RESET] anchor on the reset day, replacing any anchor.
 * - **Absence:** a transient absence or a partial scan never removes an anchor. Only an app missing from a package
 *   list that was read and is not empty loses its anchor ([staleAnchors], the marks' rule of V0.7 step 11c), and
 *   Delete all removes every anchor. The retention purge leaves anchors.
 */
object AnchorRules {
    /** The anchor to write for an app seen in a scan, or null when its stored anchor stays as it is. */
    fun onScan(
        stored: BaselineAnchor?,
        packageName: String,
        signerDigest: String,
        firstStoredDay: LocalDate?,
        today: LocalDate,
    ): BaselineAnchor? {
        val current = signerDigest.ifEmpty { null }
        return when {
            stored == null -> BaselineAnchor(packageName, firstStoredDay ?: today, current, AnchorReason.FIRST)
            current == null || stored.signerDigest == current -> null
            stored.signerDigest == null -> stored.copy(signerDigest = current)
            else -> BaselineAnchor(packageName, today, current, AnchorReason.SIGNER)
        }
    }

    /** The anchor a reset writes (FR-BASELINE-004). */
    fun reset(packageName: String, signerDigest: String, today: LocalDate) =
        BaselineAnchor(packageName, today, signerDigest.ifEmpty { null }, AnchorReason.RESET)

    /**
     * The anchors to remove after a scan: those of apps not in [listedPackages], only when the package list was read
     * and is not empty (null or empty: nothing is removed).
     */
    fun staleAnchors(anchors: Collection<BaselineAnchor>, listedPackages: Set<String>?): Set<String> =
        if (listedPackages.isNullOrEmpty()) {
            emptySet()
        } else {
            anchors.map { it.packageName }.filter { it !in listedPackages }.toSet()
        }

    /** B-01's `anchors` input (epoch days) from the stored anchors. */
    fun anchorDays(anchors: Collection<BaselineAnchor>): Map<String, Long> =
        anchors.associate { it.packageName to it.day.toEpochDay() }
}

/** The changes to `seen_finding` after a scan: rows to add (with their first-seen time) and ids to remove. */
data class SeenUpdate(val added: Map<String, Instant>, val removed: Set<String>)

/**
 * The first-seen lifetime (OD-096; V0.9 Plan §6, "Digest state"). App findings only; network findings are never
 * stored (OD-059).
 *
 * - **First shown** (no row): a row with the scan's time.
 * - **Shown again**, reviewed, or dismissed: the row stays and its time never moves.
 * - **Absent from a complete scan** (no app left unread, `incompleteApps = 0`): the row is removed; this also covers
 *   an uninstalled app and a B-01 finding gone after a reset.
 * - **Absent from a partial scan:** nothing is removed (the V0.7 step 11c lesson).
 * - **Back after it had gone:** a new row, so it is new again.
 */
object SeenRules {
    fun onScan(stored: Set<String>, shown: Collection<Finding>, complete: Boolean, at: Instant): SeenUpdate {
        val ids = shown.filter { it.subject is Subject.App }.map { it.id }.toSet()
        return SeenUpdate(
            added = (ids - stored).associateWith { at },
            removed = if (complete) stored - ids else emptySet(),
        )
    }

    /**
     * "New since your last visit (n)": the active app findings (not reviewed, not dismissed) first seen after
     * [lastVisit]. **No last visit recorded** (the first visit after the upgrade, or after Delete all): **0** (owner
     * decision, 2026-10-14); that first visit records the last visit, and from then on only findings first seen after
     * the previous visit count.
     */
    fun newSinceLastVisit(findings: Collection<Finding>, firstSeen: Map<String, Instant>, lastVisit: Instant?): Int {
        if (lastVisit == null) return 0
        return findings.count { finding ->
            val seen = firstSeen[finding.id]
            finding.subject is Subject.App && finding.status == FindingStatus.ACTIVE && seen != null &&
                seen.isAfter(lastVisit)
        }
    }
}
