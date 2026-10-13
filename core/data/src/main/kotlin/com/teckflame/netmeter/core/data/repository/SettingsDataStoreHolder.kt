package com.teckflame.netmeter.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import java.io.File

/**
 * The settings DataStore of this **process**, one per file (V0.7 step 11d). DataStore allows only one active
 * instance per file in a process, and an instance stays active until its scope is cancelled, which never happens for
 * the settings (its scope lives as long as the process). Hilt's singleton component is built once in the app, so
 * the app always had one instance; but every Hilt test builds the component again in the same process, and a second
 * instance on the same file fails at its first read ("multiple DataStores active for the same file"). The Hilt
 * module asks this holder, so every component gets the same instance: in the app nothing changes (one component,
 * one instance, created on first use as before); in tests the graphs share the one file's one instance.
 *
 * Why a holder and not a scope cancelled with the component: Hilt has no hook when a singleton component is
 * dropped, and a cancelled DataStore can't be used again. It is the pattern of DataStore's own
 * `preferencesDataStore` delegate (a process-wide instance per file), kept with this module's Okio storage and
 * fail-safe corruption handler ([createHistorySettingsDataStore]).
 */
internal object SettingsDataStoreHolder {
    private val instances = mutableMapOf<String, DataStore<Preferences>>()

    /** The instance for [file], created by [create] the first time in this process. */
    fun getOrCreate(file: File, create: () -> DataStore<Preferences>): DataStore<Preferences> =
        synchronized(instances) { instances.getOrPut(file.absolutePath, create) }
}
