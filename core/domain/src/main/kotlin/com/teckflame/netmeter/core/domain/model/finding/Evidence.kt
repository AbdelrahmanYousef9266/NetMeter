package com.teckflame.netmeter.core.domain.model.finding

import java.time.Instant

/*
 * Shared Finding model (FR-DETECT-001..003, -008; Component Architecture § Finding model; OD-043). Classification
 * (severity) and evidence level (strength of evidence) are separate; the evidence level caps the classification.
 */

/** How serious a finding is. Declared in increasing order: [compareTo] follows severity. */
enum class Classification { NORMAL, INFORMATIONAL, SUSPICIOUS, HIGH_RISK, CONFIRMED_THREAT }

/**
 * How strong the evidence is, 1 to 4, and the highest [Classification] it allows ([ceiling]). Level 4 is
 * intentionally unreachable while [AdmissibleSources] is empty (FR-DETECT-008, OD-008).
 */
@Suppress("MagicNumber") // The ranks are the documented evidence levels 1-4 themselves.
enum class EvidenceLevel(val rank: Int, val ceiling: Classification) {
    /** The app is able to do something, for example it holds a permission or special access. */
    CAPABILITY(1, Classification.SUSPICIOUS),

    /** Something was observed happening, possibly unattributed. */
    OBSERVED_BEHAVIOR(2, Classification.SUSPICIOUS),

    /** Several indicators coincide in a way a rule documents as suspicious. */
    SUSPICIOUS_CORRELATION(3, Classification.HIGH_RISK),

    /** An admissible source shows malicious behaviour. */
    MALICIOUS_EVIDENCE(4, Classification.CONFIRMED_THREAT),
}

/** What a finding is about. [key] is stable and goes into the finding's id. */
sealed interface Subject {
    val key: String

    data class App(val packageName: String) : Subject {
        override val key: String get() = "app:$packageName"
    }

    data class Network(val identifier: String) : Subject {
        override val key: String get() = "network:$identifier"
    }

    data object Device : Subject {
        override val key: String get() = "device"
    }
}

/** The kind of one evidence item. V0.5 needs capability kinds only; later versions add behaviour kinds. */
enum class EvidenceKind {
    PERMISSION_GRANTED,
    SPECIAL_ACCESS_ENABLED,
    INSTALL_SOURCE,
    TARGET_SDK,
    DEBUGGABLE,
    MONITORING_TOOL_DECLARED,

    /** V0.6: the security type Android reports for the connected Wi-Fi network (NS-01, NS-02). */
    WIFI_SECURITY_TYPE,

    /** V0.6: the Wi-Fi network asks the user to sign in (NS-03). */
    CAPTIVE_PORTAL,

    /** V0.6: a proxy is set for the Wi-Fi network (NS-04); the proxy host is never part of the evidence. */
    HTTP_PROXY,

    /**
     * V0.7 (C-01, C-02): background data sent on enough days of the correlation window. Detail: the number of
     * qualifying days, the window, N, and T; never a byte value per day.
     */
    BACKGROUND_DATA,

    /** V0.7 (C-01, C-02): a capability and a behaviour coincide as the rule documents. Detail: rule, kinds. */
    CAPABILITY_BEHAVIOUR_CORRELATION,
}

/** The Android data source an evidence item came from. None of them is admissible for level 4. */
enum class EvidenceSource {
    PACKAGE_MANAGER,
    APP_OPS,
    ACCESSIBILITY_SETTING,
    NOTIFICATION_LISTENER_SETTING,
    DEVICE_POLICY,
    POWER_MANAGER,

    /** V0.6: `WifiInfo` of the connected Wi-Fi network. */
    WIFI_INFO,

    /** V0.6: `NetworkCapabilities` of the connected Wi-Fi network. */
    NETWORK_CAPABILITIES,

    /** V0.6: `LinkProperties` of the connected Wi-Fi network. */
    LINK_PROPERTIES,

    /** V0.7: NetMeter's own stored usage history (V0.4), copied from Android's network statistics. */
    NETWORK_STATS_HISTORY,
}

/**
 * Sources whose evidence may count at level 4. **Empty by design** (FR-DETECT-008): until a real, admissible source
 * is approved (OD-004 for the source, OD-008 for what qualifies), no level-4 item and no Confirmed Threat can exist.
 */
object AdmissibleSources {
    val levelFour: Set<EvidenceSource> = emptySet()
}

/** When an evidence item was observed: one moment ([at]) or a range. */
data class ObservationWindow(val start: Instant, val end: Instant) {
    init {
        require(!end.isBefore(start)) { "Observation window ends before it starts" }
    }

    companion object {
        fun at(instant: Instant) = ObservationWindow(instant, instant)
    }
}

/** One piece of evidence. [detail] holds structured values (no free text), for example the special access's name. */
data class EvidenceItem(
    val kind: EvidenceKind,
    val level: EvidenceLevel,
    val source: EvidenceSource,
    val window: ObservationWindow,
    val detail: Map<String, String> = emptyMap(),
)

/**
 * A text the feature modules turn into words: a string key and its arguments. The domain holds no user-facing text
 * (Component Architecture §1); explanations are generated from the rule and the evidence (FR-DETECT-007).
 */
data class TextKey(val key: String, val args: Map<String, String> = emptyMap())

/** Where the user can act: always one of Android's own settings pages (FR-APPSEC-005; NetMeter changes nothing). */
enum class UserAction {
    APP_INFO,
    ACCESSIBILITY_SETTINGS,
    NOTIFICATION_ACCESS_SETTINGS,
    INSTALL_UNKNOWN_APPS_SETTINGS,

    /** V0.6: Android's Wi-Fi settings, where the user can open the network's details, sign in, or forget it. */
    WIFI_SETTINGS,

    /**
     * V0.9 (FR-BASELINE-004, owner decision for step 8): "Reset what NetMeter learned" for the app, B-01's action. Not
     * a settings page: the screens ask for a confirmation and move the app's baseline anchor to today.
     */
    RESET_BASELINE,
}

/**
 * Why a finding exists, in keys. [whatThisDoesNotProve] is required below Confirmed Threat (invariant 5).
 * [whatChanged] (V0.7, OD-067) says what raised the classification; required on every escalation (invariant 8) and
 * absent otherwise.
 */
data class Explanation(
    val summary: TextKey,
    val whyClassified: TextKey,
    val whatThisDoesNotProve: TextKey?,
    val recommendedActions: List<UserAction>,
    val whatChanged: TextKey? = null,
)

/** The user's handling of a finding (OD-046). */
enum class FindingStatus { ACTIVE, REVIEWED, DISMISSED, RESOLVED }
