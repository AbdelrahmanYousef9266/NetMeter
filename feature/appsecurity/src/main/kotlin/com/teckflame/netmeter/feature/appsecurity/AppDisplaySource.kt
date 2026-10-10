package com.teckflame.netmeter.feature.appsecurity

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
 * What the screens show about an app beyond the scan: its name, icon, and version name (V0.5 Plan §2 rows 2 and
 * 20: display only). Read on demand, never cached, stored, or logged (PRIV-CTRL-014). An interface so the
 * ViewModels can be tested without Android.
 */
internal interface AppDisplaySource {
    /** The app's name, or null if it is not installed (or not visible). */
    suspend fun label(packageName: String): String?

    suspend fun icon(packageName: String, sizePx: Int): ImageBitmap?

    suspend fun version(packageName: String): String?
}

/**
 * [AppDisplaySource] over `PackageManager`, on the I/O dispatcher. Every scanned app is visible to NetMeter (the
 * scan lists only those). `createBitmap` is from AndroidX Core KTX, already on the classpath (no new dependency).
 */
internal class AndroidAppDisplaySource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppDisplaySource {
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

    override suspend fun version(packageName: String): String? = read {
        packageManager.getPackageInfo(packageName, 0).versionName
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
internal abstract class AppSecurityFeatureModule {
    @Binds
    abstract fun bindAppDisplaySource(source: AndroidAppDisplaySource): AppDisplaySource
}
