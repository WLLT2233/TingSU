package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R

private val workspaceDateFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)

@Composable
internal fun WorkspaceModifiedDialog(parent: WorkspaceTool.Properties, dismiss: () -> Unit, save: (String) -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    fun display(instant: Instant): String = workspaceDateFormat.format(instant.atZone(zone))
    val draft = rememberTextFieldState(display(Instant.ofEpochSecond(parent.data.modified)))
    val timestamp = remember(draft.text.toString()) {
        runCatching { LocalDateTime.parse(draft.text.toString(), workspaceDateFormat).atZone(zone).toEpochSecond() }
            .getOrNull()?.takeIf { it in 0..253402300799L }
    }
    AppearanceDialog(stringResource(R.string.workspace_change_modified), dismiss, stringResource(R.string.confirm), {
        timestamp?.let { save(it.toString()) }
    }, stringResource(android.R.string.cancel), confirmEnabled = timestamp != null) {
        WorkspaceField(draft, "YYYY-MM-DD HH:MM:SS")
        AppearanceAction(stringResource(R.string.workspace_modified_now), {
            val now = display(Instant.now())
            draft.edit { replace(0, length, now) }
        })
    }
}

private data class WorkspaceAccount(val id: Int, val name: String)

@Composable
internal fun WorkspaceOwnerDialog(parent: WorkspaceTool.Properties, dismiss: () -> Unit, save: (String) -> Unit) {
    val context = LocalContext.current
    var uid by rememberSaveable(parent.path) { mutableStateOf(parent.data.uid) }
    var gid by rememberSaveable(parent.path) { mutableStateOf(parent.data.gid) }
    var choosing by rememberSaveable(parent.path) { mutableStateOf<String?>(null) }
    var query by rememberSaveable(choosing) { mutableStateOf("") }
    val accounts by produceState(emptyList<WorkspaceAccount>(), parent) {
        value = withContext(Dispatchers.IO) {
            val androidIds = mapOf(0 to "root", 1000 to "system", 1001 to "radio", 1002 to "bluetooth",
                1003 to "graphics", 1007 to "log", 1010 to "wifi", 1013 to "media", 1047 to "cameraserver",
                2000 to "shell", 3003 to "inet", 65534 to "nobody")
            val base = (androidIds.keys + listOfNotNull(parent.data.uid.toIntOrNull(), parent.data.gid.toIntOrNull()))
                .map { id -> WorkspaceAccount(id, androidIds[id].orEmpty()) }
            @Suppress("DEPRECATION")
            val apps = context.packageManager.getInstalledApplications(0).map {
                WorkspaceAccount(it.uid, it.loadLabel(context.packageManager).toString())
            }
            (base + apps).groupBy { it.id }.map { (id, items) -> WorkspaceAccount(id, items.map { it.name }.filter(String::isNotEmpty).distinct().joinToString(" · ")) }.sortedBy { it.id }
        }
    }
    fun label(id: String) = accounts.firstOrNull { it.id.toString() == id }?.name?.takeUnless(String::isBlank)?.let { "$it ($id)" } ?: id
    val axis = choosing
    if (axis == null) AppearanceDialog(stringResource(R.string.workspace_ownership), dismiss, stringResource(R.string.confirm), {
        save("$uid:$gid")
    }, stringResource(android.R.string.cancel)) {
        AppearanceChoice(stringResource(R.string.workspace_permission_owner), label(uid), onClick = { choosing = "uid" })
        AppearanceChoice(stringResource(R.string.workspace_permission_group), label(gid), onClick = { choosing = "gid" })
    } else {
        val select: (String) -> Unit = { if (axis == "uid") uid = it else gid = it; choosing = null }
        val numeric = query.toIntOrNull()?.takeIf { it >= 0 }?.toString()
        val shown = accounts.filter { it.name.contains(query, ignoreCase = true) || it.id.toString().contains(query) }
        AppearanceDialog(stringResource(if (axis == "uid") R.string.workspace_permission_owner else R.string.workspace_permission_group),
            { choosing = null }, stringResource(R.string.confirm), { numeric?.let(select) },
            cancelLabel = stringResource(android.R.string.cancel), confirmEnabled = numeric != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WorkspaceField(query, { query = it }, stringResource(R.string.workspace_account_search))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(shown, key = { it.id }) { account ->
                        AppearanceChoice(label(account.id.toString()), onClick = { select(account.id.toString()) })
                    }
                }
                FlowRow { AppearanceCopy(stringResource(R.string.workspace_account_numeric_hint)) }
            }
        }
    }
}
