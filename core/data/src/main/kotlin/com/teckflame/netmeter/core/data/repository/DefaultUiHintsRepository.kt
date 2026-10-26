package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.ui.UiHints
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UiHintsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * [UiHintsRepository] over the settings (V0.96 UX-06, UX-07): the values are part of [HistorySettingsRepository]'s
 * one atomic write, in the same DataStore file (no new file), so every settings write keeps them and Delete all
 * data, which writes fresh settings, resets them.
 */
internal class DefaultUiHintsRepository @Inject constructor(private val settings: HistorySettingsRepository) :
    UiHintsRepository {
    override fun hints(): Flow<UiHints> = settings.settings().map { it.ui }.distinctUntilChanged()

    override suspend fun update(transform: (UiHints) -> UiHints) {
        settings.update { it.copy(ui = transform(it.ui)) }
    }
}
