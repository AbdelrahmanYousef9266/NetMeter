package com.teckflame.netmeter.feature.privacy

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * App names and icons for the capability lists, looked up for display only, never cached, stored, or logged
 * (PRIV-CTRL-014). Same approach as `:feature:appsecurity` (features do not share code with each other).
 */
internal interface PrivacyDisplaySource {
    suspend fun label(packageName: String): String?

    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap?
}

/** The device's API level, so the rows that exist on it can be chosen (and tested on the JVM). */
internal fun interface SdkLevel {
    fun get(): Int
}

internal class AndroidPrivacyDisplaySource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : PrivacyDisplaySource {
    private val packageManager: PackageManager get() = context.packageManager

    override suspend fun label(packageName: String): String? = read {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    }

    override suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = read {
        val drawable = packageManager.getApplicationIcon(packageName)
        val bitmap = createBitmap(sizePx, sizePx)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap()
    }

    private suspend fun <T> read(block: () -> T): T? = withContext(ioDispatcher) {
        try {
            block()
        } catch (_: PackageManager.NameNotFoundException) {
            null // Uninstalled since the scan.
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PrivacyFeatureModule {
    @Binds
    abstract fun bindDisplaySource(source: AndroidPrivacyDisplaySource): PrivacyDisplaySource

    companion object {
        @Provides
        fun provideSdkLevel(): SdkLevel = SdkLevel { Build.VERSION.SDK_INT }
    }
}
