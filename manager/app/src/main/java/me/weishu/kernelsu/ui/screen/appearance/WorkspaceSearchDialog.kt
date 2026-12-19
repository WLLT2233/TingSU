package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceSearchHit
import me.weishu.kernelsu.files.WorkspaceSearchResult
import me.weishu.kernelsu.files.WorkspaceStorage
import java.io.File

@Composable
internal fun WorkspaceSearchDialog(
    storage: WorkspaceStorage,
    directory: String,
    onDismiss: () -> Unit,
    onPick: (WorkspaceSearchHit) -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable(directory) { mutableStateOf("") }
    var hidden by rememberSaveable(directory) { mutableStateOf(false) }
    var submitted by rememberSaveable(directory) { mutableStateOf<String?>(null) }
    val result by key(directory, submitted, hidden) {
        produceState<Result<WorkspaceSearchResult>?>(null) {
            val term = submitted ?: return@produceState
            try {
                value = Result.success(storage.searchShared(directory, term, hidden))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                value = Result.failure(e)
            }
        }
    }
    AppearanceDialog(stringResource(R.string.workspace_search), onDismiss, stringResource(R.string.close), onDismiss) {
        AppearanceCopy(directory)
        WorkspaceField(query, { query = it.take(255) }, stringResource(R.string.workspace_search_name))
        AppearanceToggle(stringResource(R.string.workspace_show_hidden), hidden, { hidden = it })
        AppearanceAction(stringResource(R.string.workspace_search), { submitted = query.trim() }, query.isNotBlank())
        val error = result?.exceptionOrNull()
        val matches = result?.getOrNull()
        when {
            error != null -> AppearanceCopy(context.getString(if (error is WorkspaceAccessError) error.label else R.string.workspace_read_failed))
            matches != null -> {
                if (matches.limited) AppearanceCopy(stringResource(R.string.workspace_search_limit))
                if (matches.skipped) AppearanceCopy(stringResource(R.string.workspace_search_skipped))
                if (matches.hits.isEmpty()) AppearanceCopy(stringResource(R.string.workspace_no_results))
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(matches.hits, key = { it.path }) { hit ->
                        val file = File(hit.path)
                        AppearanceChoice(file.name, summary = file.parent, onClick = { onPick(hit) })
                    }
                }
            }
            submitted != null -> AppearanceCopy(stringResource(R.string.workspace_directory_loading))
        }
    }
}
