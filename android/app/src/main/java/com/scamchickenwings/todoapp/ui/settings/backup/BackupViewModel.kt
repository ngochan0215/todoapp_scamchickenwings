package com.scamchickenwings.todoapp.ui.settings.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.export.BackupFile
import com.scamchickenwings.todoapp.data.repository.BackupRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupException
import com.scamchickenwings.todoapp.domain.model.BackupSummary
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.ui.dataWrite
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [toRestore] is the backup the user chose, waiting for their yes. */
data class BackupState(
    val loaded: Boolean = false,
    val lastExportAt: Long? = null,
    val lastExportFormat: ExportFormat? = null,
    val busy: Boolean = false,
    val toRestore: BackupSummary? = null,
)

sealed interface BackupEvent {
    data object Exported : BackupEvent
    data object Restored : BackupEvent

    /** [error] is null for a database error (F12). */
    data class Failed(val error: BackupError?) : BackupEvent
}

/** S14: export (F08) and import (F13). An import is read and checked first, then confirmed. */
@HiltViewModel
class BackupViewModel
@Inject
constructor(
    private val repository: BackupRepository,
    settings: SettingsRepository,
    private val todayProvider: TodayProvider,
) : ViewModel() {
    private val busy = MutableStateFlow(false)
    private val chosen = MutableStateFlow<BackupFile?>(null)

    val state: StateFlow<BackupState> =
        combine(settings.settings, busy, chosen) { saved, working, file ->
            BackupState(true, saved.lastExportAt, saved.lastExportFormat, working, file?.summary)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupState())

    private val _events = Channel<BackupEvent>(Channel.BUFFERED)
    val events: Flow<BackupEvent> = _events.receiveAsFlow()

    /** The day in the suggested file name. */
    fun today(): LocalDate = todayProvider.today()

    fun export(target: Uri, format: ExportFormat) = run {
        repository.export(target, format)
        BackupEvent.Exported
    }

    fun open(source: Uri) = run {
        chosen.value = repository.open(source)
        null
    }

    fun cancelRestore() {
        chosen.value = null
    }

    fun restore() {
        val file = chosen.value ?: return
        chosen.value = null
        run {
            repository.restore(file)
            BackupEvent.Restored
        }
    }

    private fun run(block: suspend () -> BackupEvent?) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            val event = try {
                dataWrite(failed = BackupEvent.Failed(null), block)
            } catch (e: BackupException) {
                BackupEvent.Failed(e.error)
            } finally {
                busy.value = false
            }
            if (event != null) _events.send(event)
        }
    }
}
