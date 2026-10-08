package com.teckflame.netmeter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.teckflame.netmeter.core.data.history.HistorySyncOnOpen
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.navigation.NetMeterNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Single activity hosting the Compose navigation graph. Edge-to-edge on every supported API level. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Copies usage history when NetMeter is opened (OD-033, OD-034); nothing runs in the background. */
    @Inject
    lateinit var historySync: HistorySyncOnOpen

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Debug builds log each copy's counts and duration (TC-V04-013); release builds do nothing.
        HistorySyncDiagnostics.watch(this, historySync)
        setContent {
            NetMeterTheme {
                NetMeterNavHost(
                    versionName = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE.toLong(),
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        historySync.onStarted()
    }

    override fun onStop() {
        historySync.onStopped(changingConfigurations = isChangingConfigurations)
        super.onStop()
    }
}
