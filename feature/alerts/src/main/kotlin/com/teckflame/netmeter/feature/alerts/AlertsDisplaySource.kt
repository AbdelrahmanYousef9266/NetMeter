package com.teckflame.netmeter.feature.alerts

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * An app's name and icon for the alert rows and detail (display only, as App Security's V0.5 Plan §2 row 2): read
 * on demand from `PackageManager`, never cached, stored, or logged (PRIV-CTRL-014). An interface so the ViewModels
 * can be tested without Android.
 */
internal interface AlertsDisplaySource {
    /** The app's name, or null if it is not installed (or not visible). */
    suspend fun label(packageName: String): String?

    /** V0.96 UX-10: the app's icon at [sizePx], or null (the screens show the generic icon). Display only. */
    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = null
}

internal class AndroidAlertsDisplaySource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AlertsDisplaySource {
    override suspend fun label(packageName: String): String? = withContext(ioDispatcher) {
        try {
            val packageManager = context.packageManager
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null // Uninstalled since the scan.
        }
    }

    override suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = withContext(ioDispatcher) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = createBitmap(sizePx, sizePx)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        } catch (_: PackageManager.NameNotFoundException) {
            null // Uninstalled since the scan.
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AlertsFeatureModule {
    @Binds
    abstract fun bindAlertsDisplaySource(source: AndroidAlertsDisplaySource): AlertsDisplaySource
}
