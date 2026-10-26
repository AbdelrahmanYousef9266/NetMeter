package com.teckflame.netmeter.core.domain.model.ui

/**
 * The screens with a "What NetLucid checks" card (V0.96 UX-06). [key] names the screen's stored value and never
 * changes, so a renamed constant keeps the user's choice.
 */
enum class ChecksScreen(val key: String) {
    SECURITY_ALERTS("security_alerts"),
    APP_SECURITY("app_security"),
    PRIVACY_MONITOR("privacy_monitor"),
    NETWORK_SECURITY("network_security"),
}

/**
 * Where one screen's "What NetLucid checks" card stands (V0.96 UX-06): expanded on the first view of the screen
 * ([UNSEEN]), then collapsed by default ([SEEN]); once the user opens or closes it, that choice ([EXPANDED],
 * [COLLAPSED]) is kept.
 */
enum class ChecksCardChoice {
    UNSEEN,
    SEEN,
    EXPANDED,
    COLLAPSED,
    ;

    /** Whether the card starts expanded when the screen opens. */
    val expandedOnOpen: Boolean get() = this == UNSEEN || this == EXPANDED
}

/**
 * UI-only values kept on this phone (V0.96 UX-06, UX-07; privacy architecture's data inventory): which explanations
 * the user has already seen and how they left them. No data about the phone, the network, or any app. Stored in the
 * settings DataStore with the other settings, so Delete all data resets them (RISK-090).
 *
 * @property checksCards each screen's card; a screen not in the map is [ChecksCardChoice.UNSEEN].
 * @property privacyCardSeen whether the dashboard's full privacy card has been shown once (UX-07).
 */
data class UiHints(
    val checksCards: Map<ChecksScreen, ChecksCardChoice> = emptyMap(),
    val privacyCardSeen: Boolean = false,
) {
    /** The card's state on [screen]. */
    fun checksCard(screen: ChecksScreen): ChecksCardChoice = checksCards[screen] ?: ChecksCardChoice.UNSEEN

    /** After [screen] has shown its card for the first time: collapsed by default from then on. */
    fun afterOpening(screen: ChecksScreen): UiHints =
        if (checksCard(screen) == ChecksCardChoice.UNSEEN) withCard(screen, ChecksCardChoice.SEEN) else this

    /** The user opened ([expanded] true) or closed the card on [screen]: kept for the next visits. */
    fun withChoice(screen: ChecksScreen, expanded: Boolean): UiHints =
        withCard(screen, if (expanded) ChecksCardChoice.EXPANDED else ChecksCardChoice.COLLAPSED)

    /** After the dashboard has shown the full privacy card once: a one-line row from then on (UX-07). */
    fun afterPrivacyCardShown(): UiHints = copy(privacyCardSeen = true)

    private fun withCard(screen: ChecksScreen, choice: ChecksCardChoice): UiHints =
        copy(checksCards = checksCards + (screen to choice))
}
