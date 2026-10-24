package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.repository.UiHintsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * V0.96 UX-06: a screen's "What NetLucid checks" card. [open] tells whether the card starts expanded (the screen's
 * first view, or the user's last choice) and records that the screen has shown it; [choose] keeps the user's choice.
 * Delete all data resets both (the values are part of the settings, [UiHintsRepository]).
 */
class ChecksCardUseCase @Inject constructor(private val hints: UiHintsRepository) {
    /** Whether [screen]'s card starts expanded now; from then on it starts collapsed unless the user opens it. */
    suspend fun open(screen: ChecksScreen): Boolean {
        val expanded = hints.hints().first().checksCard(screen).expandedOnOpen
        hints.update { it.afterOpening(screen) }
        return expanded
    }

    /** The user opened ([expanded] true) or closed [screen]'s card. */
    suspend fun choose(screen: ChecksScreen, expanded: Boolean) {
        hints.update { it.withChoice(screen, expanded) }
    }
}
