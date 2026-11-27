package com.flauschcode.broccoli.ui.settings

import com.flauschcode.broccoli.ui.components.DismissButton
import com.flauschcode.broccoli.ui.components.ConfirmButton
import com.flauschcode.broccoli.ui.components.SegSwitch
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import com.flauschcode.broccoli.ui.components.LocalMessages
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.backup.v2.BackupPreferences
import com.flauschcode.broccoli.backup.v2.MergeSummary
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.components.SegItem
import com.flauschcode.broccoli.ui.graphViewModel
import com.flauschcode.broccoli.ui.theme.Corner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupResult {
    data class BackedUp(val written: Int, val deleted: Int, val unchanged: Int) : BackupResult
    data object Exported : BackupResult
    data class Restored(val summary: MergeSummary) : BackupResult
    data class Failed(val message: String) : BackupResult
}

class BackupViewModel(graph: ApplicationComponent) : ViewModel() {
    private val manager = graph.backupManager()
    private val scheduler = graph.backupScheduler()
    private val app = graph.application()
    val prefs: BackupPreferences = graph.backupPreferences()

    var busy by mutableStateOf(false); private set
    var result by mutableStateOf<BackupResult?>(null)

    fun chooseFolder(uri: Uri) {
        app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs.folderUri?.takeIf { it != uri }?.let { old ->
            try { app.contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (e: Exception) {}
        }
        prefs.folderUri = uri
        backUpNow()
    }

    fun folderName(uri: Uri?): String? = uri?.let { DocumentFile.fromTreeUri(app, it)?.name ?: it.lastPathSegment }

    fun setAuto(on: Boolean) { prefs.autoBackup = on; if (on) scheduler.onDataChanged() }

    private fun run(block: suspend () -> BackupResult) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            result = try { block() } catch (e: Exception) { BackupResult.Failed(e.message ?: e.javaClass.simpleName) }
            busy = false
        }
    }

    fun backUpNow() = run { withContext(Dispatchers.IO) { manager.backupToFolder() }.let { BackupResult.BackedUp(it.written, it.deleted, it.unchanged) } }
    fun exportZip(uri: Uri) = run { withContext(Dispatchers.IO) { manager.exportZip(uri) }; BackupResult.Exported }
    fun restore(uri: Uri, folder: Boolean) = run { BackupResult.Restored(withContext(Dispatchers.IO) { manager.restore(uri, folder) }) }
    fun suggestedZipName() = manager.suggestedZipName()
}

@Composable
fun BackupScreen(back: () -> Unit) {
    val vm = graphViewModel { BackupViewModel(it) }
    val context = LocalContext.current
    val folder by rememberPreference(BackupPreferences.FOLDER) { vm.prefs.folderUri }
    val auto by rememberPreference(BackupPreferences.AUTO) { vm.prefs.autoBackup }
    val lastAt by rememberPreference(BackupPreferences.LAST_AT) { vm.prefs.lastBackupAt }
    val lastError by rememberPreference(BackupPreferences.LAST_ERROR) { vm.prefs.lastError }
    var confirmRestore by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            vm.chooseFolder(uri)
            if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> uri?.let(vm::exportZip) }
    val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { confirmRestore = it to false } }
    val restoreFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let { confirmRestore = it to true } }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.backup_and_restore)) },
                navigationIcon = { IconButton(shapes = IconButtonDefaults.shapes(), onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            // Restoring and exporting show their progress here, without blocking the page.
            if (vm.busy) item { LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp)) }
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = androidx.compose.foundation.shape.RoundedCornerShape(Corner.xl), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudSync, null, Modifier.size(28.dp))
                            Text(stringResource(R.string.backup_folder), style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 12.dp))
                        }
                        Text(
                            vm.folderName(folder)?.let { stringResource(R.string.backup_folder_chosen, it) } ?: stringResource(R.string.backup_folder_explainer),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        when {
                            lastError != null -> Text(stringResource(R.string.last_backup_failed, lastError!!), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            lastAt > 0 -> Text(stringResource(R.string.last_backup) + ": " + DateUtils.getRelativeTimeSpanString(lastAt), style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            FilledTonalButton(onClick = { pickFolder.launch(null) }, shapes = ButtonDefaults.shapes()) {
                                Icon(Icons.Outlined.Folder, null, Modifier.size(18.dp)); Text(stringResource(if (folder == null) R.string.choose_folder else R.string.change_folder), Modifier.padding(start = 6.dp))
                            }
                            // While it works, the button holds a loading indicator instead of a dialog blocking the page.
                            Button(onClick = vm::backUpNow, enabled = folder != null && !vm.busy, shapes = ButtonDefaults.shapes()) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(stringResource(R.string.back_up_now), Modifier.graphicsLayer { alpha = if (vm.busy) 0f else 1f })
                                    if (vm.busy) LoadingIndicator(Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.backup)) }
            item {
                SegSwitch(
                    0, 2, stringResource(R.string.auto_backup), supporting = stringResource(R.string.auto_backup_summary),
                    leading = { Icon(Icons.Outlined.Autorenew, null) },
                    checked = auto, enabled = folder != null, onCheckedChange = vm::setAuto,
                )
            }
            item { SegItem(1, 2, stringResource(R.string.export_zip), supporting = stringResource(R.string.export_zip_summary), leading = { Icon(Icons.Outlined.Archive, null) }, onClick = { export.launch(vm.suggestedZipName()) }) }

            item { SectionTitle(stringResource(R.string.restore)) }
            if (folder != null) item {
                SegItem(0, 3, stringResource(R.string.restore_from_backup_folder), supporting = vm.folderName(folder), leading = { Icon(Icons.Outlined.Restore, null) }, onClick = { confirmRestore = folder!! to true })
            }
            item { SegItem(if (folder != null) 1 else 0, if (folder != null) 3 else 2, stringResource(R.string.restore_from_other_folder), leading = { Icon(Icons.Outlined.FolderOpen, null) }, onClick = { restoreFolder.launch(null) }) }
            item {
                SegItem(
                    if (folder != null) 2 else 1, if (folder != null) 3 else 2, stringResource(R.string.restore_from_file), supporting = stringResource(R.string.restore_from_file_summary),
                    leading = { Icon(Icons.Outlined.UploadFile, null) },
                    onClick = { restoreFile.launch(arrayOf("application/zip", "application/octet-stream", "application/broccoli", "*/*")) },
                )
            }
            item {
                Text(stringResource(R.string.backup_format_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp, 16.dp))
            }
        }
    }


    confirmRestore?.let { (uri, isFolder) ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            icon = { Icon(Icons.Outlined.Restore, null) },
            title = { Text(stringResource(R.string.restore_recipes)) },
            text = { Text(stringResource(R.string.restore_merge_explainer)) },
            confirmButton = { ConfirmButton(stringResource(R.string.restore), onClick = { confirmRestore = null; vm.restore(uri, isFolder) }) },
            dismissButton = { DismissButton({ confirmRestore = null }) },
        )
    }

    // Success is a snackbar; only a failure stops you with a dialog.
    val messages = LocalMessages.current
    LaunchedEffect(vm.result) {
        val r = vm.result ?: return@LaunchedEffect
        val text = when (r) {
            is BackupResult.BackedUp -> context.getString(R.string.backup_result, r.written, r.deleted, r.unchanged)
            BackupResult.Exported -> context.getString(R.string.export_done)
            is BackupResult.Restored -> context.getString(R.string.restore_result, r.summary.inserted, r.summary.updated, r.summary.skipped)
            is BackupResult.Failed -> return@LaunchedEffect
        }
        vm.result = null
        messages.show(text)
    }

    (vm.result as? BackupResult.Failed)?.let { r ->
        AlertDialog(
            onDismissRequest = { vm.result = null },
            title = { Text(stringResource(R.string.something_went_wrong)) },
            text = { Text(r.message) },
            confirmButton = { ConfirmButton(stringResource(android.R.string.ok), onClick = { vm.result = null }) },
        )
    }
}
