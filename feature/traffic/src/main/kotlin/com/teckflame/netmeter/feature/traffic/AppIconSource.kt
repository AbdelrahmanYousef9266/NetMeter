package com.teckflame.netmeter.feature.traffic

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

/** App icons for the App usage list (OD-028). An interface so the ViewModel can be tested without Android. */
internal fun interface AppIconSource {
    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap?
}

/**
 * [AppIconSource] over `PackageManager`, on the I/O dispatcher. Only packages visible through the launcher
 * `<queries>` (ADR-0013) have icons; others return null and the screen shows the generic icon. Not cached or
 * stored. `createBitmap` is from AndroidX Core KTX, already on the classpath through Compose (no new dependency).
 */
internal class AndroidAppIconSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppIconSource {
    override suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = withContext(ioDispatcher) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = createBitmap(sizePx, sizePx)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        } catch (_: PackageManager.NameNotFoundException) {
            null // Uninstalled since the usage was recorded.
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrafficFeatureModule {
    @Binds
    abstract fun bindAppIconSource(source: AndroidAppIconSource): AppIconSource
}
