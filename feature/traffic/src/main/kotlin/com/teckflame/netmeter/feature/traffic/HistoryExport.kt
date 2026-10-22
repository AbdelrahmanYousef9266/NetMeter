package com.teckflame.netmeter.feature.traffic

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.ExportUsageHistoryUseCase
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** The name of an app key in the exported file: the current label, else the package name, else the category label. */
internal fun interface HistoryExportNames {
    suspend fun nameOf(key: AppKey): String
}

/** Writes the exported text, UTF-8 encoded, to the document the user picked ([target] is its content URI). */
internal fun interface UsageHistoryFileWriter {
    suspend fun write(target: String, text: String)
}

/** [HistoryExportNames] over [AppLabelSource] and the category labels of App usage (FR-TRAFFIC-009). */
internal class AndroidHistoryExportNames @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val labels: AppLabelSource,
) : HistoryExportNames {
    override suspend fun nameOf(key: AppKey): String = when (key) {
        is AppKey.Package -> labels.label(key.packageName) ?: key.packageName
        is AppKey.Category -> context.getString(key.category.label())
    }
}

/**
 * [UsageHistoryFileWriter] over the content resolver, on the I/O dispatcher. Mode "wt" replaces an existing file's
 * contents. No other copy is written anywhere (OD-035).
 */
internal class AndroidUsageHistoryFileWriter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UsageHistoryFileWriter {
    override suspend fun write(target: String, text: String) = withContext(ioDispatcher) {
        val stream = context.contentResolver.openOutputStream(target.toUri(), "wt")
            ?: throw IOException("The document could not be opened")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class HistoryExportModule {
    @Binds
    abstract fun bindHistoryExportNames(names: AndroidHistoryExportNames): HistoryExportNames

    @Binds
    abstract fun bindUsageHistoryFileWriter(writer: AndroidUsageHistoryFileWriter): UsageHistoryFileWriter
}

/** The result shown once in a snackbar after an export. */
internal enum class ExportMessage { EXPORTED, FAILED }

/**
 * Export on UI-SCR-022 (FR-TRAFFIC-008, OD-035). [confirming]: the warning dialog is shown; [inProgress]: the file is
 * being written; [message]: a result not yet shown.
 */
internal data class HistoryExportUiState(
    val confirming: Boolean = false,
    val inProgress: Boolean = false,
    val message: ExportMessage? = null,
)

/**
 * Export of the stored history (FR-TRAFFIC-008, OD-035): the warning first; then the screen opens Android's file
 * picker with [suggestedFileName]; then the CSV is written to the picked document only. Nothing is written if the
 * user cancels the warning or the picker. The warning survives recreation and process death ([SavedStateHandle]).
 */
@HiltViewModel
internal class HistoryExportViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val exportHistory: ExportUsageHistoryUseCase,
    private val names: HistoryExportNames,
    private val writer: UsageHistoryFileWriter,
    private val clock: Clock,
) : ViewModel() {
    private val progress = MutableStateFlow(Progress())

    val uiState: StateFlow<HistoryExportUiState> =
        combine(savedState.getStateFlow(KEY_CONFIRMING, false), progress.asStateFlow()) { confirming, current ->
            HistoryExportUiState(confirming, current.inProgress, current.message)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HistoryExportUiState())

    /** "Export" in the top app bar: shows the warning; ignored while an export is being written. */
    fun onExport() {
        if (progress.value.inProgress) return
        savedState[KEY_CONFIRMING] = true
    }

    /** "Cancel" or dismissing the warning: nothing is written. */
    fun onDismiss() {
        savedState[KEY_CONFIRMING] = false
    }

    /** "Export" in the warning: closes it; the screen then opens the file picker with this name. */
    fun onConfirm(): String {
        savedState[KEY_CONFIRMING] = false
        return suggestedFileName()
    }

    /**
     * The picker's result: the picked document, or null if the user cancelled (nothing is written). A second
     * document while one is being written is ignored, so the history is never written twice at once.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any write failure is shown as "Couldn't export"
    fun onTargetChosen(target: String?) {
        if (target == null || progress.value.inProgress) return
        progress.value = Progress(inProgress = true)
        viewModelScope.launch {
            val message = try {
                writer.write(target, exportHistory { names.nameOf(it) })
                ExportMessage.EXPORTED
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                ExportMessage.FAILED
            }
            progress.value = Progress(message = message)
        }
    }

    fun onMessageShown() {
        progress.value = progress.value.copy(message = null)
    }

    /** `netlucid-usage-history-{yyyy-MM-dd}.csv`, with today's local date (V0.95.1: NetLucid). */
    fun suggestedFileName(): String = "netlucid-usage-history-${clock.now().atZone(clock.zone()).toLocalDate()}.csv"

    private data class Progress(val inProgress: Boolean = false, val message: ExportMessage? = null)

    internal companion object {
        const val KEY_CONFIRMING = "exportConfirming"
    }
}
