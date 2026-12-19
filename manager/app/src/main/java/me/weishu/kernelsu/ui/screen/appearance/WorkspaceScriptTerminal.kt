package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WorkspaceAccessError
import me.weishu.kernelsu.files.WorkspaceBackend
import me.weishu.kernelsu.files.WorkspaceScriptSession
import me.weishu.kernelsu.files.WorkspaceStorage

internal class WorkspaceScriptLaunch(val path: String, val backend: WorkspaceBackend, val arguments: List<String>, val busybox: Boolean, val shell: Boolean = false) {
    // Recomposition, back-stack changes and lifecycle restoration must not run a confirmed script twice.
    val started = AtomicBoolean(false)
}

private class WorkspaceTerminalControl {
    val lines = Channel<String>(8)
    private var session: WorkspaceScriptSession? = null
    @Volatile var stopped = false
        private set

    @Synchronized fun attach(value: WorkspaceScriptSession): Boolean {
        if (stopped) return false
        session = value
        return true
    }

    @Synchronized fun detach() { session = null }

    @Synchronized fun stop() {
        if (stopped) return
        stopped = true
        lines.cancel()
        val active = session ?: return
        Dispatchers.IO.dispatch(EmptyCoroutineContext) { active.stop() }
    }
}

@Composable
internal fun WorkspaceScriptTerminal(script: WorkspaceScriptLaunch, storage: WorkspaceStorage, dismiss: () -> Unit) {
    val context = LocalContext.current
    val control = remember(script) { WorkspaceTerminalControl() }
    var output by remember(script) { mutableStateOf("") }
    val input = rememberTextFieldState()
    var connected by remember(script) { mutableStateOf(false) }
    var inputClosed by remember(script) { mutableStateOf(false) }
    var status by remember(script) { mutableStateOf("") }
    val scroll = rememberScrollState()
    DisposableEffect(control) { onDispose { control.stop() } }
    val stickToBottom = scroll.value >= scroll.maxValue
    LaunchedEffect(output) { if (stickToBottom) scroll.scrollTo(scroll.maxValue) }
    LaunchedEffect(control) {
        if (!script.started.compareAndSet(false, true)) {
            status = context.getString(R.string.workspace_script_closed)
            return@LaunchedEffect
        }
        try {
            val code = storage.withScript(script.backend, script.path, script.arguments, script.busybox, script.shell) { session ->
                if (!control.attach(session)) return@withScript null
                try {
                    withContext(Dispatchers.Main) { connected = true }
                    coroutineScope {
                        val writer = launch(Dispatchers.IO) {
                            try {
                                session.input.bufferedWriter(Charsets.UTF_8).use { stdin ->
                                    for (line in control.lines) {
                                        stdin.write(line)
                                        stdin.write("\n")
                                        stdin.flush()
                                    }
                                }
                            } catch (_: IOException) {
                                withContext(Dispatchers.Main) { connected = false }
                            }
                        }
                        try {
                            session.output.reader(Charsets.UTF_8).use { stdout ->
                                val buffer = CharArray(2048)
                                while (true) {
                                    val n = stdout.read(buffer)
                                    if (n < 0) break
                                    val chunk = String(buffer, 0, n)
                                    withContext(Dispatchers.Main) { output = (output + chunk).takeLast(32_768) }
                                }
                            }
                            if (control.stopped) null else session.waitFor()
                        } finally {
                            writer.cancel()
                        }
                    }
                } finally {
                    control.detach()
                }
            }
            if (!control.stopped && code != null) status = context.getString(R.string.workspace_script_exit, code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!control.stopped) status = if (e is WorkspaceAccessError) context.getString(e.label)
                else e.localizedMessage ?: context.getString(R.string.file_terminal_start_failed)
        } finally {
            connected = false
        }
    }

    val submit: () -> Unit = {
        val line = input.text.toString()
        if (connected && !inputClosed && control.lines.trySend(line).isSuccess) {
            if (script.shell) output = (output + line + "\n").takeLast(32_768)
            input.edit { replace(0, length, "") }
        }
    }
    val ink = Color(0xFFEAEAEA)
    val actionInk = Color(0xFF9DC7FF)
    val style = TextStyle(color = ink, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
    val transcript = remember(output) { workspaceTerminalTranscript(output) }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF111111)).safeDrawingPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (script.shell) script.path else File(script.path).name, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.workspace_script_terminal_identity, stringResource(script.backend.label)),
                        color = Color.LightGray, fontSize = 12.sp)
                }
                TextButton(onClick = dismiss) { Text(stringResource(R.string.close), color = actionInk) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 12.dp)) {
                SelectionContainer { BasicText(transcript, style = style) }
                if (status.isNotEmpty()) {
                    Text(status, Modifier.padding(top = 10.dp), color = actionInk, fontSize = 13.sp)
                }
            }
            if (connected && !inputClosed) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { input.edit { replace(selection.min, selection.max, "\t") } }) { Text("Tab", color = actionInk) }
                    TextButton(onClick = { input.edit { selection = TextRange.Zero } }) { Text("Home", color = actionInk) }
                    TextButton(onClick = { input.edit { selection = TextRange(length) } }) { Text("End", color = actionInk) }
                    TextButton(onClick = { inputClosed = true; control.lines.close() }) {
                        Text(stringResource(R.string.workspace_terminal_end_input), color = actionInk)
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFF252525)).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(state = input, modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                        textStyle = style, cursorBrush = SolidColor(ink), lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), onKeyboardAction = { submit() },
                        inputTransformation = InputTransformation {
                            if (length > 4096 || asCharSequence().any { it == '\n' || it == '\r' || it == '\u0000' }) {
                                revertAllChanges()
                            }
                        }, decorator = { field ->
                            Box {
                                if (input.text.isEmpty()) Text(stringResource(R.string.workspace_script_reply), color = Color.LightGray, style = style)
                                field()
                            }
                        })
                    TextButton(onClick = submit) { Text(stringResource(R.string.workspace_script_send), color = actionInk) }
                }
            }
            if (connected && inputClosed) Text(stringResource(R.string.workspace_terminal_stdin_closed), color = actionInk)
            if (status.isEmpty()) {
                TextButton(onClick = {
                    control.stop()
                    connected = false
                    status = context.getString(R.string.workspace_script_closed)
                }) { Text(stringResource(R.string.file_terminal_stop), color = actionInk) }
            }
        }
    }
}
