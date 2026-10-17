package com.teckflame.netmeter.core.domain.rules

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAssessment
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineOutcome
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import java.time.Instant

/*
 * Ports to the detection engine (V0.7 Plan §1, OD-066, ADR-0017). The rules live in `:core:detection`, which depends
 * on this module; `:core:domain` depends on nothing, so its use cases reach the rules only through these interfaces.
 * `:app` binds them to the engine; tests get the real rules through `:core:testing` (`TestFindingRules`).
 */

/**
 * Something the detection engine kept back (V0.7 step 7: a finding or escalation above the ceiling, an escalation the
 * Finding model refused, an escalation without its finding). Always a programming error: [RejectionPolicy]. Holds the
 * rule id and the reason only, never a subject (no package name can reach a message or a log).
 */
data class RuleRejection(val ruleId: String, val reason: String)

/** A rule set's findings and what the engine kept back (the kept-back findings are not in [findings]). */
data class RuleOutcome(val findings: List<Finding>, val rejected: List<RuleRejection> = emptyList())

/** The app rules (R-01..R-09): every finding about [app], installed from [source], checked at [at]. */
interface AppFindingRules {
    /**
     * The id of every rule these rules can report (V0.7 step 11c). With the package list, the scan knows the id of
     * every finding an installed app could have, so it removes a mark only for an app that is no longer installed.
     */
    val ruleIds: Set<String>

    fun check(app: InstalledApp, source: InstallSource, at: Instant): RuleOutcome

    /** [check]'s findings only; for callers that cannot get a rejection (tests: `TestFindingRules` fails on one). */
    fun evaluate(app: InstalledApp, source: InstallSource, at: Instant): List<Finding> = check(app, source, at).findings
}

/** The network rules (NS-01..NS-04): every finding about the connected Wi-Fi network in [snapshot]. */
fun interface NetworkFindingRules {
    fun check(snapshot: NetworkSecuritySnapshot, at: Instant): RuleOutcome

    /** [check]'s findings only, as [AppFindingRules.evaluate]. */
    fun evaluate(snapshot: NetworkSecuritySnapshot, at: Instant): List<Finding> = check(snapshot, at).findings
}

/**
 * The correlation rules (C-01, C-02; V0.7 Plan §3, OD-069, OD-077) over every scanned app's findings and the stored
 * background history. Without Usage Access or enough history they emit nothing and say why
 * ([CorrelationOutcome.status]).
 */
interface CorrelationRules {
    /**
     * The id of every rule that makes its own finding (V0.7 step 11c: C-02; C-01 escalates R-02's finding, whose id
     * is R-02's), for the same purpose as [AppFindingRules.ruleIds].
     */
    val ruleIds: Set<String>

    fun evaluate(apps: List<AppFindings>, history: BackgroundHistory, at: Instant): CorrelationOutcome
}

/**
 * The history port (V0.7 Plan §3.3, §8): background bytes sent per app and day over [CorrelationWindow], from
 * NetMeter's own stored history, in **one** query for all apps (RISK-060). Implemented in `:core:data`; never throws
 * (a failed read is [BackgroundHistory.Unreadable], missing Usage Access [BackgroundHistory.NoUsageAccess]).
 */
fun interface BackgroundHistorySource {
    suspend fun read(window: CorrelationWindow): BackgroundHistory
}

/**
 * The behavioural baseline rule B-01 (V0.9 Plan §2, §3; OD-090, OD-092) in two phases (V0.9 step 7, RISK-070):
 * [assess] is the statistic over the stored history alone, so the scan runs it concurrently with the inventory and the
 * other rules; [evaluate] then applies the scope (not pre-installed, own user ID), the suppression by an active C-01 or
 * C-02 finding, and makes the findings.
 */
interface BaselineRules {
    /** The id of every rule these rules can report (B-01), for the same purpose as [AppFindingRules.ruleIds]. */
    val ruleIds: Set<String>

    /** Phase 1: a verdict per app with history; [anchors] are each app's anchor (epoch day), if any. */
    fun assess(history: BaselineHistory, covered: CoveredRange, anchors: Map<String, Long>): BaselineAssessment

    /** Phase 2: the findings for [apps] (their findings after correlation) from [assessment], made at [at]. */
    fun evaluate(apps: List<AppFindings>, assessment: BaselineAssessment, at: Instant): BaselineOutcome
}

/**
 * V0.9 (FR-BASELINE-001, V0.9 Plan §2): background bytes sent per app and day over a [BaselineWindow] (28 + 3 days),
 * summed over networks, package rows only, from NetMeter's own stored history in **one** grouped query, plus each
 * app's first stored day. Implemented in `:core:data`; never throws (a failed read is [BaselineHistory.Unreadable],
 * missing Usage Access [BaselineHistory.NoUsageAccess]).
 */
fun interface BaselineHistorySource {
    suspend fun read(window: BaselineWindow): BaselineHistory
}

/**
 * V0.9 fix 1 (V0.9 Plan §2): the days the history copy has examined ([CoveredRange]), from the history settings'
 * copied range and the first stored day. Implemented in `:core:data`; never throws (unknown is
 * [CoveredRange.NOTHING]).
 */
fun interface CoveredRangeSource {
    suspend fun coveredRange(): CoveredRange
}

/**
 * What a use case does when the engine kept something back (V0.7 step 8). Bound in `:app`: [FailFast] in debug builds,
 * so a rule bug stops the developer at once; [Drop] in release builds, where the kept-back finding is simply not shown
 * (the engine has already left it out). Nothing is logged in either case.
 */
fun interface RejectionPolicy {
    fun onRejected(rejected: List<RuleRejection>)

    companion object {
        val FailFast = RejectionPolicy { rejected ->
            check(rejected.isEmpty()) { "The detection engine kept back findings (a rule bug): $rejected" }
        }

        val Drop = RejectionPolicy { }
    }
}
