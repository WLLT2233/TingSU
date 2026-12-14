package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R

private class ShellSession {
    val commands = Channel<String>(capacity = 8)
    private var process: Process? = null
    private var closed = false

    @Synchronized
    fun start(directory: java.io.File): Process? {
        if (closed) return null
        return ProcessBuilder("/system/bin/sh").directory(directory).redirectErrorStream(true).start()
            .also { process = it }
    }

    @Synchronized
    fun close() {
        closed = true
        commands.close()
        process?.destroyForcibly()
        process = null
    }
}

@Composable
internal fun LocalTerminalScreen() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var session by remember { mutableStateOf<ShellSession?>(null) }
    var connected by remember(session) { mutableStateOf(false) }
    val active = session
    DisposableEffect(active) { onDispose { active?.close() } }
    LaunchedEffect(active) {
        if (active == null) return@LaunchedEffect
        val shell = withContext(Dispatchers.IO) { runCatching { active.start(context.filesDir) }.getOrNull() }
        if (shell == null) {
            output = context.getString(R.string.file_terminal_start_failed)
            return@LaunchedEffect
        }
        try {
            connected = true
            coroutineScope {
                val writer = launch(Dispatchers.IO) {
                    try {
                        shell.outputStream.bufferedWriter().use { stdin ->
                            for (line in active.commands) {
                                stdin.write(line)
                                stdin.newLine()
                                stdin.flush()
                            }
                        }
                    } catch (_: IOException) {
                        active.close()
                    }
                }
                try {
                    withContext(Dispatchers.IO) {
                        shell.inputStream.reader().use { stdout ->
                            val buffer = CharArray(2048)
                            while (true) {
                                val size = stdout.read(buffer)
                                if (size < 0) break
                                val chunk = String(buffer, 0, size)
                                withContext(Dispatchers.Main) { output = (output + chunk).takeLast(32_768) }
                            }
                        }
                    }
                } catch (_: IOException) {
                    // Closing the session also closes the process streams.
                } finally {
                    writer.cancel()
                    active.close()
                }
            }
        } finally {
            connected = false
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(output) { scroll.scrollTo(scroll.maxValue) }
    val submit = {
        val line = input.trimEnd()
        if (line.isNotBlank() && connected && active?.commands?.trySend(line)?.isSuccess == true) {
            output = (output + "\n> " + line + "\n").takeLast(32_768)
            input = ""
        }
    }
    val ink = fileWorkspaceInk()
    val font = TextStyle(color = ink, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
    WorkspaceFrame(stringResource(R.string.file_terminal), Modifier.imePadding()) {
        AppearanceCopy(stringResource(R.string.file_terminal_hint))
        AppearancePanel(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(12.dp)) { BasicText(output, style = font) }
        }
        if (connected) AppearancePanel(Modifier.fillMaxWidth()) {
            BasicTextField(input, { input = it.take(4096).replace('\n', ' ').replace('\r', ' ') },
                modifier = Modifier.fillMaxWidth().padding(12.dp), cursorBrush = SolidColor(ink), textStyle = font,
                singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (connected) {
                AppearanceAction(stringResource(R.string.file_terminal_send), submit, enabled = input.isNotBlank())
                AppearanceAction(stringResource(R.string.file_terminal_stop), { session = null })
            } else AppearanceAction(stringResource(R.string.file_terminal_start), { output = ""; session = ShellSession() })
            AppearanceAction(stringResource(R.string.file_terminal_clear), { output = "" })
        }
    }
}
