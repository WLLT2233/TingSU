package me.weishu.kernelsu.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.window.WindowDialog
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.registry.RegistryUrls
import me.weishu.kernelsu.ui.component.markdown.MarkdownContent
import me.weishu.kernelsu.ui.screen.appearance.AppearanceDialog

@Composable
internal fun LoadingDialogCoui(visible: Boolean) {
    if (!visible) return
    WindowDialog(show = true, title = stringResource(R.string.refresh_refresh)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            InfiniteProgressIndicator()
        }
    }
}

@Composable
internal fun ConfirmDialogCoui(
    visuals: ConfirmDialogVisuals,
    confirm: () -> Unit,
    dismiss: () -> Unit,
    showDialog: MutableState<Boolean>,
) {
    if (!showDialog.value) return
    val close = { showDialog.value = false; dismiss() }
    AppearanceDialog(
        title = visuals.title,
        onDismiss = close,
        confirmLabel = visuals.confirm ?: stringResource(android.R.string.ok),
        onConfirm = { showDialog.value = false; confirm() },
        cancelLabel = visuals.dismiss ?: stringResource(android.R.string.cancel),
    ) {
        visuals.content?.let {
            if (visuals.isRestricted || visuals.isHtml || visuals.isMarkdown) {
                androidx.compose.foundation.layout.Box(Modifier.heightIn(max = 300.dp)) {
                    MarkdownContent(
                        content = it,
                        isMarkdown = !visuals.isHtml,
                        restrictedBaseUrl = RegistryUrls.DEFAULT_BASE_URL.takeIf { visuals.isRestricted || visuals.isHtml },
                    )
                }
            } else {
                Text(it)
            }
        }
    }
}
