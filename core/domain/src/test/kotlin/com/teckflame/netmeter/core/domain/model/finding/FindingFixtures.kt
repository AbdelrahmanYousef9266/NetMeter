package com.teckflame.netmeter.core.domain.model.finding

import java.time.Instant

/** Shared fixtures for the Finding model tests (TC-V05-001, -002). */
internal object FindingFixtures {
    val scan: Instant = Instant.parse("2026-10-09T12:00:00Z")
    val later: Instant = Instant.parse("2026-10-10T12:00:00Z")
    val app = Subject.App("com.example.app")

    fun item(
        level: EvidenceLevel = EvidenceLevel.CAPABILITY,
        kind: EvidenceKind = EvidenceKind.SPECIAL_ACCESS_ENABLED,
        source: EvidenceSource = EvidenceSource.ACCESSIBILITY_SETTING,
        detail: Map<String, String> = mapOf("access" to "accessibility"),
    ) = EvidenceItem(kind, level, source, ObservationWindow.at(scan), detail)

    val accessibility = item()
    val notificationAccess = item(
        source = EvidenceSource.NOTIFICATION_LISTENER_SETTING,
        detail = mapOf("access" to "notification_listener"),
    )
    val sideloaded = item(
        kind = EvidenceKind.INSTALL_SOURCE,
        source = EvidenceSource.PACKAGE_MANAGER,
        detail = mapOf("category" to "SIDELOADED"),
    )

    val explanation = Explanation(
        summary = TextKey("finding_summary", mapOf("app" to "Example")),
        whyClassified = TextKey("finding_why_capability"),
        whatThisDoesNotProve = TextKey("finding_does_not_prove"),
        recommendedActions = listOf(UserAction.ACCESSIBILITY_SETTINGS, UserAction.APP_INFO),
    )

    /** The explanation of an escalation: the same keys plus what changed (invariant 8). */
    val escalated = explanation.copy(whatChanged = TextKey("finding_what_changed", mapOf("from" to "INFORMATIONAL")))

    fun create(
        classification: Classification = Classification.INFORMATIONAL,
        evidence: List<EvidenceItem> = listOf(accessibility),
        explanation: Explanation = this.explanation,
        ruleId: String = "R-02",
        ruleVersion: Int = 1,
        subject: Subject = app,
    ): FindingResult = Finding.create(
        ruleId = ruleId,
        ruleVersion = ruleVersion,
        subject = subject,
        classification = classification,
        evidence = evidence,
        explanation = explanation,
        seenAt = scan,
    )

    fun created(result: FindingResult): Finding =
        (result as? FindingResult.Created)?.finding ?: error("Expected a finding, got $result")
}
