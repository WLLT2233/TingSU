package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.files.WORKSPACE_TEXT_LIMIT
import me.weishu.kernelsu.files.WorkspaceTextPage

private val shellTokens = Regex("""#[^\n]*|"[^"\n]*"|'[^'\n]*'|\$[A-Za-z_][A-Za-z_0-9]*|\b(?:if|then|else|elif|fi|for|in|do|done|while|case|esac|function|return|exit|export|printf|read|echo)\b""")

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WorkspaceTextEditor(tool: WorkspaceTool.Text, saving: Boolean, dismiss: () -> Unit, save: (Int, String) -> Unit) {
    var index by remember(tool.document) { mutableIntStateOf(0) }
    val shown = index
    key(tool.document, shown) {
        val page by produceState<Result<WorkspaceTextPage>?>(null) {
            value = withContext(Dispatchers.IO) { runCatching { tool.document.page(shown) } }
        }
        val loaded = page?.getOrNull()
        if (loaded != null) WorkspaceTextEditorPage(tool, loaded, shown, saving, dismiss, { index = it }) { save(shown, it) }
        else AppearanceDialog(File(tool.path).name, dismiss, stringResource(R.string.close), dismiss) {
            AppearanceCopy(stringResource(if (page == null) R.string.file_picker_loading else R.string.workspace_read_failed))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceTextEditorPage(tool: WorkspaceTool.Text, page: WorkspaceTextPage, index: Int, saving: Boolean,
    dismiss: () -> Unit, switch: (Int) -> Unit, save: (String) -> Unit) {
    val state = rememberTextFieldState(page.text)
    val draft = state.text.toString()
    val dirty = draft != page.text
    val valid = page.validUtf8 && remember(draft) { draft.toByteArray(Charsets.UTF_8).size <= WORKSPACE_TEXT_LIMIT && '\u0000' !in draft }
    var confirmClose by remember { mutableStateOf(false) }
    val close: () -> Unit = { if (!saving) { if (dirty) confirmClose = true else dismiss() } }
    val ink = fileWorkspaceInk()
    val surface = fileWorkspaceSurface()
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val measurer = rememberTextMeasurer()
    val firstLine = tool.document.sections[index].firstLine
    val lineStarts = remember(draft) { buildList { add(0); draft.forEachIndexed { i, char -> if (char == '\n') add(i + 1) } } }
    val light = ink.luminance() < 0.5f
    val gutter = TextStyle(color = ink.copy(alpha = 0.55f), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
    val transform = remember(tool.path, light) {
        if (!tool.path.endsWith(".sh", ignoreCase = true)) null else OutputTransformation {
            shellTokens.findAll(asCharSequence()).take(6000).forEach { token ->
                val color = when (token.value.first()) {
                    '#' -> if (light) Color(0xFF526C38) else Color(0xFFA1BD75)
                    '"', '\'' -> if (light) Color(0xFF9B4A0F) else Color(0xFFFFBC80)
                    '$' -> if (light) Color(0xFF0B6876) else Color(0xFF83DDDF)
                    else -> if (light) Color(0xFF6348A3) else Color(0xFFC9AAFF)
                }
                addStyle(SpanStyle(color = color), token.range.first, token.range.last + 1)
            }
        }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(surface).safeDrawingPadding().imePadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(File(tool.path).name, title = true)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AppearanceAction(stringResource(R.string.close), close, enabled = !saving)
                AppearanceAction(stringResource(R.string.workspace_undo), { state.undoState.undo() }, enabled = !saving && state.undoState.canUndo)
                AppearanceAction(stringResource(R.string.workspace_redo), { state.undoState.redo() }, enabled = !saving && state.undoState.canRedo)
                AppearanceAction(stringResource(R.string.home_custom_save), { save(draft) }, enabled = !saving && valid && dirty)
            }
            if (saving) AppearanceCopy(stringResource(R.string.file_picker_loading))
            if (!page.validUtf8) AppearanceCopy(stringResource(R.string.workspace_editor_binary))
            else if (!valid) AppearanceCopy(stringResource(R.string.workspace_editor_limit))
            if (tool.document.sections.size > 1) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppearanceAction(stringResource(R.string.workspace_history_back), { switch(index - 1) }, index > 0 && !dirty && !saving)
                    AppearanceCopy(stringResource(R.string.workspace_editor_page, index + 1, tool.document.sections.size))
                    AppearanceAction(stringResource(R.string.workspace_history_forward), { switch(index + 1) },
                        index < tool.document.sections.lastIndex && !dirty && !saving)
                }
                if (dirty) AppearanceCopy(stringResource(R.string.workspace_editor_page_dirty))
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Canvas(Modifier.width(54.dp).fillMaxHeight().background(ink.copy(alpha = 0.05f))) {
                    val current = layout ?: return@Canvas
                    val top = scroll.value.toFloat()
                    val start = current.getLineForVerticalPosition(top)
                    val end = current.getLineForVerticalPosition(top + size.height)
                    for (visualLine in start..end) {
                        val row = lineStarts.binarySearch(current.getLineStart(visualLine))
                        if (row < 0) continue
                        val number = measurer.measure((firstLine + row).toString(), style = gutter)
                        drawText(number, topLeft = Offset(size.width - number.size.width - 6.dp.toPx(),
                            current.getLineTop(visualLine) - top))
                    }
                }
                BasicTextField(state, Modifier.weight(1f).fillMaxHeight().padding(start = 6.dp),
                    readOnly = !page.validUtf8 || saving,
                    textStyle = TextStyle(color = ink, fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    lineLimits = TextFieldLineLimits.MultiLine(), cursorBrush = SolidColor(ink), scrollState = scroll,
                    inputTransformation = InputTransformation { if (length > WORKSPACE_TEXT_LIMIT) revertAllChanges() },
                    outputTransformation = transform, onTextLayout = { getLayout -> layout = getLayout() })
            }
            val cursor = state.selection.end.coerceIn(0, draft.length)
            val row = firstLine + draft.take(cursor).count { it == '\n' }
            val column = cursor - (if (cursor == 0) -1 else draft.lastIndexOf('\n', cursor - 1))
            AppearanceCopy(stringResource(R.string.workspace_editor_cursor, row, column))
        }
    }
    if (confirmClose) AppearanceDialog(stringResource(R.string.workspace_editor_discard), { confirmClose = false },
        stringResource(R.string.confirm), dismiss, stringResource(android.R.string.cancel))
}
