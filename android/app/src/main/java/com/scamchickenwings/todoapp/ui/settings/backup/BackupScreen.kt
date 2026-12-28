package com.scamchickenwings.todoapp.ui.settings.backup

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupSummary
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.formatMoment
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import kotlinx.coroutines.launch

@Composable
fun BackupRoute(onBack: () -> Unit, viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Null: the user went back without choosing a file.
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri, ExportFormat.JSON)
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.export(uri, ExportFormat.CSV)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.open(uri)
    }

    fun <T> ActivityResultLauncher<T>.launchOrSay(input: T) {
        try {
            launch(input)
        } catch (e: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(resources.getString(R.string.backup_error_no_picker)) }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                BackupEvent.Exported -> R.string.backup_exported
                BackupEvent.Restored -> R.string.backup_restored
                is BackupEvent.Failed -> event.error?.message ?: R.string.error_generic
            }
            snackbar.showSnackbar(resources.getString(message), duration = context.snackbarDuration())
        }
    }
    BackupScreen(
        state = state,
        snackbar = snackbar,
        actions = BackupActions(
            back = onBack,
            exportJson = { saveJson.launchOrSay("todoapp-backup-${viewModel.today()}.json") },
            exportCsv = { saveCsv.launchOrSay("todoapp-csv-${viewModel.today()}.zip") },
            // Any type: some file apps do not know .json. The file itself is checked when it is read.
            chooseBackup = { openFile.launchOrSay(arrayOf("*/*")) },
            restore = viewModel::restore,
            cancelRestore = viewModel::cancelRestore,
        ),
    )
}

class BackupActions(
    val back: () -> Unit,
    val exportJson: () -> Unit,
    val exportCsv: () -> Unit,
    val chooseBackup: () -> Unit,
    val restore: () -> Unit,
    val cancelRestore: () -> Unit,
)

/** S14 Backup and restore. */
@Composable
fun BackupScreen(state: BackupState, snackbar: SnackbarHostState, actions: BackupActions) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = actions.back, title = stringResource(R.string.backup_title)) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(top = Spacing.x8, bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            BackupCard(stringResource(R.string.backup_export_title), stringResource(R.string.backup_export_body)) {
                if (state.loaded) SupportText(lastExport(state))
                PrimaryButton(stringResource(R.string.backup_export_json), actions.exportJson, enabled = !state.busy)
                SecondaryButton(stringResource(R.string.backup_export_csv), actions.exportCsv, enabled = !state.busy)
                SupportText(stringResource(R.string.backup_csv_note))
            }
            BackupCard(stringResource(R.string.backup_import_title), stringResource(R.string.backup_import_body)) {
                SecondaryButton(stringResource(R.string.backup_import), actions.chooseBackup, enabled = !state.busy)
            }
            SupportText(stringResource(R.string.backup_privacy))
        }
    }
    state.toRestore?.let { backup ->
        DangerDialog(
            title = stringResource(R.string.backup_restore_title),
            body = restoreBody(backup),
            confirm = stringResource(R.string.backup_restore_confirm),
            onConfirm = actions.restore,
            onDismiss = actions.cancelRestore,
        )
    }
}

@Composable
private fun BackupCard(title: String, body: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.detailCard().padding(Spacing.x16), verticalArrangement = Arrangement.spacedBy(Spacing.x12)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(body, style = TodoTheme.type.bodyDefault, color = MaterialTheme.colorScheme.onSurface)
        content()
    }
}

@Composable
private fun SupportText(text: String) {
    Text(text, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun lastExport(state: BackupState): String {
    val at = state.lastExportAt ?: return stringResource(R.string.backup_never)
    val format = state.lastExportFormat ?: return stringResource(R.string.backup_last, formatMoment(at))
    return stringResource(R.string.backup_last_format, formatMoment(at), format.name)
}

/** What is in the file and what it replaces, so the wrong file is noticed in time. */
@Composable
private fun restoreBody(backup: BackupSummary): String {
    val habits = pluralStringResource(R.plurals.habits_count, backup.habits, backup.habits)
    val todos = pluralStringResource(R.plurals.todos_count, backup.todos, backup.todos)
    val at = backup.exportedAt ?: return stringResource(R.string.backup_restore_body, habits, todos)
    return stringResource(R.string.backup_restore_body_dated, formatMoment(at.toEpochMilli()), habits, todos)
}

private val BackupError.message: Int
    get() = when (this) {
        BackupError.NOT_A_BACKUP -> R.string.backup_error_not_a_backup
        BackupError.NEWER_VERSION -> R.string.backup_error_newer
        BackupError.DAMAGED -> R.string.backup_error_damaged
        BackupError.FILE_ACCESS -> R.string.backup_error_file
    }
