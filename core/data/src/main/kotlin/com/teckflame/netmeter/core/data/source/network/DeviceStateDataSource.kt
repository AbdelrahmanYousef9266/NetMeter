package com.teckflame.netmeter.core.data.source.network

import android.content.Context
import android.database.ContentObserver
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/** Device settings that explain the network state. An interface so the repository can be tested without Android. */
internal interface DeviceStateDataSource {
    /** Emits whether airplane mode is on, now and on every change. Listens only while collected. */
    fun airplaneMode(): Flow<Boolean>
}

/**
 * [DeviceStateDataSource] reading `Settings.Global.AIRPLANE_MODE_ON` (FR-NET-001). A content observer is
 * registered only while the flow is collected. No permission is needed to read this setting (checked on the
 * phone with the platform probe).
 */
internal class AndroidDeviceStateDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DeviceStateDataSource {
    override fun airplaneMode(): Flow<Boolean> = callbackFlow {
        val resolver = context.contentResolver
        fun airplaneModeOn() = Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(airplaneModeOn())
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON), false, observer)
        trySend(airplaneModeOn())
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()
}
