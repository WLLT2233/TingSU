package me.weishu.kernelsu.ui.component.dialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.weishu.kernelsu.data.registry.RegistryUrls
import me.weishu.kernelsu.ui.component.markdown.MarkdownContent
import me.weishu.kernelsu.ui.component.material.ExpressiveDialog

@Composable
fun LoadingDialogMaterial(
    showDialog: MutableState<Boolean>,
) {
    if (showDialog.value) {
        Dialog(
            onDismissRequest = { },
            // Keep the dialog non-dismissible
            properties = DialogProperties(
                dismissOnClickOutside = false,
                dismissOnBackPress = false,
            )
        ) {
            Surface(
                modifier = Modifier.size(100.dp), shape = MaterialTheme.shapes.extraLarge
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            }
        }
    }
}

@Composable
fun ConfirmDialogMaterial(
    visuals: ConfirmDialogVisuals,
    confirm: () -> Unit,
    dismiss: () -> Unit,
    showDialog: MutableState<Boolean>
) {
    if (showDialog.value) {
        val close = {
            dismiss()
            showDialog.value = false
        }
        ConfirmDialogMaterialContent(
            title = visuals.title,
            confirmLabel = visuals.confirm ?: stringResource(android.R.string.ok),
            secondaryLabel = visuals.dismiss ?: stringResource(android.R.string.cancel),
            onConfirm = { confirm(); showDialog.value = false },
            onDismiss = close,
            content = visuals.content?.let { content ->
                {
                    when {
                        // Registry content (and any HTML, which only comes from the registry) is rendered locked down.
                        visuals.isRestricted || visuals.isHtml -> MarkdownContent(
                            content = content,
                            isMarkdown = !visuals.isHtml,
                            restrictedBaseUrl = RegistryUrls.DEFAULT_BASE_URL,
                        )
                        visuals.isMarkdown -> MarkdownContent(content = content, isMarkdown = true)
                        else -> Text(text = content)
                    }
                }
            },
        )
    }
}

@Composable
internal fun ConfirmDialogMaterialContent(
    title: String,
    confirmLabel: String,
    secondaryLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSecondary: () -> Unit = onDismiss,
    confirmEnabled: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = content,
        confirmButton = { TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onSecondary) { Text(secondaryLabel) } },
    )
}
