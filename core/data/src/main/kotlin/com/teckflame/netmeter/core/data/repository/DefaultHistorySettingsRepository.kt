package com.teckflame.netmeter.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.model.ui.ChecksCardChoice
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.model.ui.UiHints
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.FileSystem
import okio.Path.Companion.toPath
import java.io.File
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * [HistorySettingsRepository] over one Preferences DataStore file (FR-APP-004, OD-020): `files/datastore/`
 * [FILE_NAME] in the app's private storage, excluded from backup (PRIV-CTRL-003). DataStore reads and writes on its
 * own I/O scope, so callers only suspend; [update] is one atomic write.
 *
 * Unknown or unreadable values fall back to defaults, never an error: a corrupt file is replaced fail-safe
 * ([createHistorySettingsDataStore]), an unknown retention name gives the default, and a copied range is used only
 * when both of its days are present.
 */
internal class DefaultHistorySettingsRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    HistorySettingsRepository {
    override fun settings(): Flow<HistorySettings> = dataStore.data.map(::toSettings)

    override suspend fun current(): HistorySettings = settings().first()

    override suspend fun update(transform: (HistorySettings) -> HistorySettings) {
        dataStore.edit { preferences ->
            val next = transform(toSettings(preferences))
            preferences.clear()
            preferences[RETENTION] = next.retention.name
            next.historyStart?.let { preferences[HISTORY_START] = it.toEpochMilli() }
            next.copyFloor?.let { preferences[COPY_FLOOR] = it.toEpochMilli() }
            next.copied?.let {
                preferences[COPIED_FROM] = it.from.toEpochDay()
                preferences[COPIED_THROUGH] = it.through.toEpochDay()
            }
            next.alertsLastVisit?.let { preferences[ALERTS_LAST_VISIT] = it.toEpochMilli() }
            next.ui.checksCards.forEach { (screen, choice) -> preferences[checksCardKey(screen)] = choice.name }
            if (next.ui.privacyCardSeen) preferences[PRIVACY_CARD_SEEN] = true
        }
    }

    companion object {
        /** The DataStore name; the file is `files/datastore/`[FILE_NAME]. */
        const val DATASTORE_NAME = "netmeter_settings"

        const val FILE_NAME = "$DATASTORE_NAME.preferences_pb"

        private val RETENTION = stringPreferencesKey("retention")
        private val HISTORY_START = longPreferencesKey("history_start_epoch_millis")
        private val COPIED_FROM = longPreferencesKey("copied_from_epoch_day")
        private val COPIED_THROUGH = longPreferencesKey("copied_through_epoch_day")
        private val COPY_FLOOR = longPreferencesKey("copy_floor_epoch_millis")

        /** V0.9 (OD-096): the last visit of the Security Alerts list after a completed scan. */
        private val ALERTS_LAST_VISIT = longPreferencesKey("alerts_last_visit_epoch_millis")

        /**
         * V0.96 (UX-06): each screen's "What NetLucid checks" card, `ui_checks_card_<screen>` = a
         * [ChecksCardChoice] name. UI-only; reset by Delete all data with every other setting.
         */
        internal fun checksCardKey(screen: ChecksScreen) = stringPreferencesKey("ui_checks_card_${screen.key}")

        /** V0.96 (UX-07): the dashboard's full privacy card has been shown once. UI-only, as above. */
        private val PRIVACY_CARD_SEEN = booleanPreferencesKey("ui_privacy_card_seen")

        /**
         * What replaces a corrupt file (OD-037, fail-safe): default settings plus a copy-only floor of [now]. The lost
         * file may have held a history-start cutoff, so no day on or before today is copied again; stored history is
         * kept (the floor deletes nothing).
         */
        internal fun failSafePreferences(now: Instant): Preferences =
            mutablePreferencesOf(COPY_FLOOR to now.toEpochMilli())

        internal fun toSettings(preferences: Preferences): HistorySettings {
            val from = preferences[COPIED_FROM]
            val through = preferences[COPIED_THROUGH]
            return HistorySettings(
                retention = RetentionPeriod.entries.firstOrNull { it.name == preferences[RETENTION] }
                    ?: RetentionPeriod.DEFAULT,
                historyStart = preferences[HISTORY_START]?.let(Instant::ofEpochMilli),
                copyFloor = preferences[COPY_FLOOR]?.let(Instant::ofEpochMilli),
                copied = if (from != null && through != null && from <= through) {
                    CopiedRange(LocalDate.ofEpochDay(from), LocalDate.ofEpochDay(through))
                } else {
                    null
                },
                alertsLastVisit = preferences[ALERTS_LAST_VISIT]?.let(Instant::ofEpochMilli),
                ui = UiHints(
                    checksCards = ChecksScreen.entries.mapNotNull { screen ->
                        ChecksCardChoice.entries.firstOrNull { it.name == preferences[checksCardKey(screen)] }
                            ?.let { screen to it }
                    }.toMap(),
                    privacyCardSeen = preferences[PRIVACY_CARD_SEEN] == true,
                ),
            )
        }
    }
}

/**
 * The settings DataStore. A corrupt file never crashes the app: it is replaced, fail-safe, by default settings plus
 * a copy-only floor of [now] ([DefaultHistorySettingsRepository.failSafePreferences]), so a lost history-start
 * cutoff can never let deleted days be copied back (OD-037). Stored history is not touched.
 *
 * Okio storage with the system file system: its atomic move replaces the old file on every platform (on the JVM
 * through NIO `Files.move`), so the same code also works in JVM tests on Windows, where the default storage's
 * `File.renameTo` cannot replace an existing file.
 */
internal fun createHistorySettingsDataStore(
    scope: CoroutineScope,
    now: () -> Instant,
    produceFile: () -> File,
): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) { produceFile().absolutePath.toPath() },
    corruptionHandler = ReplaceFileCorruptionHandler { DefaultHistorySettingsRepository.failSafePreferences(now()) },
    scope = scope,
)
