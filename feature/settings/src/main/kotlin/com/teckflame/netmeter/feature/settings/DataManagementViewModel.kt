package com.teckflame.netmeter.feature.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveRetentionUseCase
import com.teckflame.netmeter.core.domain.usecase.SetRetentionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** A result shown once in a snackbar. */
internal enum class DataMessage { DELETED, DELETE_FAILED, RETENTION_FAILED }

/**
 * Data management (UI-SCR-023). [retention] is null until the stored setting is read. [pendingRetention]: a shorter
 * period waiting for confirmation; [confirmingDeleteAll]: the delete-all dialog is shown; [working]: a change is
 * being written.
 */
internal data class DataManagementUiState(
    val retention: RetentionPeriod? = null,
    val pendingRetention: RetentionPeriod? = null,
    val confirmingDeleteAll: Boolean = false,
    val working: Boolean = false,
    val message: DataMessage? = null,
)

/**
 * Exposes Data management as one [StateFlow] (UI-SCR-023, FR-APP-004, FR-APP-005, FR-TRAFFIC-007).
 *
 * A longer retention period is saved at once; a shorter one only after "Delete older days", because it deletes the
 * older days now. Delete all runs only after its dialog. Each change, once confirmed, is finished even if the user
 * leaves the screen ([NonCancellable]); delete all is crash-safe on its own (OD-037). The open dialogs are kept in
 * [SavedStateHandle], so they survive recreation and process death.
 */
@HiltViewModel
internal class DataManagementViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    observeRetention: ObserveRetentionUseCase,
    private val setRetention: SetRetentionUseCase,
    private val deleteAllData: DeleteAllDataUseCase,
) : ViewModel() {
    private val progress = MutableStateFlow(Progress())

    val uiState: StateFlow<DataManagementUiState> = combine(
        observeRetention().onStart<RetentionPeriod?> { emit(null) },
        savedState.getStateFlow<String?>(KEY_PENDING_RETENTION, null),
        savedState.getStateFlow(KEY_CONFIRMING_DELETE_ALL, false),
        progress,
    ) { retention, pending, confirmingDeleteAll, current ->
        DataManagementUiState(
            retention = retention,
            pendingRetention = pending?.let(RetentionPeriod::valueOf),
            confirmingDeleteAll = confirmingDeleteAll,
            working = current.working,
            message = current.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DataManagementUiState())

    fun onRetentionSelected(selected: RetentionPeriod) {
        val current = uiState.value.retention ?: return
        when {
            selected == current -> Unit
            selected.days < current.days -> savedState[KEY_PENDING_RETENTION] = selected.name
            else -> write(DataMessage.RETENTION_FAILED) { setRetention(selected) }
        }
    }

    /** "Delete older days": saves the shorter period, which deletes the older days now. */
    fun onRetentionConfirmed() {
        val pending = uiState.value.pendingRetention ?: return
        savedState[KEY_PENDING_RETENTION] = null
        write(DataMessage.RETENTION_FAILED) { setRetention(pending) }
    }

    fun onRetentionDismissed() {
        savedState[KEY_PENDING_RETENTION] = null
    }

    fun onDeleteAll() {
        savedState[KEY_CONFIRMING_DELETE_ALL] = true
    }

    fun onDeleteAllDismissed() {
        savedState[KEY_CONFIRMING_DELETE_ALL] = false
    }

    fun onDeleteAllConfirmed() {
        savedState[KEY_CONFIRMING_DELETE_ALL] = false
        write(DataMessage.DELETE_FAILED, success = DataMessage.DELETED) { deleteAllData() }
    }

    fun onMessageShown() {
        progress.value = progress.value.copy(message = null)
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any failure is shown; nothing is logged (OD-038)
    private fun write(failure: DataMessage, success: DataMessage? = null, change: suspend () -> Unit) {
        if (progress.value.working) return
        progress.value = Progress(working = true)
        viewModelScope.launch {
            val message = withContext(NonCancellable) {
                try {
                    change()
                    success
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    failure
                }
            }
            progress.value = Progress(message = message)
        }
    }

    private data class Progress(val working: Boolean = false, val message: DataMessage? = null)

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_PENDING_RETENTION = "pendingRetention"
        const val KEY_CONFIRMING_DELETE_ALL = "confirmingDeleteAll"
    }
}
