package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.ui.UiHints
import com.teckflame.netmeter.core.domain.repository.UiHintsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [UiHintsRepository] for ViewModel tests (V0.96 UX-06, UX-07). */
class FakeUiHintsRepository(initial: UiHints = UiHints()) : UiHintsRepository {
    private val state = MutableStateFlow(initial)

    val value: UiHints get() = state.value

    override fun hints(): Flow<UiHints> = state

    override suspend fun update(transform: (UiHints) -> UiHints) {
        state.update(transform)
    }
}
