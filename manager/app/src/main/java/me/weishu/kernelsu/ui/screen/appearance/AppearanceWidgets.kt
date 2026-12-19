package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Slider
import io.github.suqi8.coui.kmp.basic.BasicComponent as CouiComponent
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import io.github.suqi8.coui.kmp.basic.Slider as CouiSlider
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.basic.TextButton as CouiButton
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.window.WindowDialog as CouiDialog
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference as CouiSwitchPreference
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun AppearancePanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiCard(modifier, onClick = onClick, content = content)
        UiStyle.Miuix -> MiuixCard(modifier, onClick = onClick, content = content)
        UiStyle.Material -> if (onClick == null) Card(modifier, content = content)
            else Card(onClick = onClick, modifier = modifier, content = content)
    }
}

@Composable
internal fun AppearanceCopy(text: String, modifier: Modifier = Modifier, title: Boolean = false) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiText(text, modifier = modifier,
            style = if (title) COUITheme.textStyles.bodyL else COUITheme.textStyles.bodyS)
        UiStyle.Miuix -> MiuixText(text, modifier = modifier,
            style = if (title) MiuixTheme.textStyles.headline1 else MiuixTheme.textStyles.body2)
        UiStyle.Material -> Text(text, modifier = modifier,
            style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun AppearanceAction(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiButton(text, onClick = onClick, enabled = enabled)
        UiStyle.Miuix -> MiuixButton(text, onClick = onClick, enabled = enabled)
        UiStyle.Material -> TextButton(onClick = onClick, enabled = enabled) { Text(text) }
    }
}

@Composable
internal fun AppearanceChoice(
    title: String,
    summary: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiComponent(title = title, summary = summary, startAction = leading,
            enabled = enabled, onClick = onClick)
        UiStyle.Miuix -> BasicComponent(title = title, summary = summary, startAction = leading,
            enabled = enabled, onClick = onClick)
        UiStyle.Material -> ListItem(
            modifier = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = leading, supportingContent = summary?.let { { Text(it) } },
            content = { Text(title) },
        )
    }
}

@Composable
internal fun AppearanceToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit,
    summary: String? = null, enabled: Boolean = true) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiSwitchPreference(checked = checked, onCheckedChange = onChange,
            title = title, summary = summary, enabled = enabled)
        UiStyle.Miuix -> SwitchPreference(title = title, summary = summary, checked = checked, onCheckedChange = onChange, enabled = enabled)
        UiStyle.Material -> ListItem(
            modifier = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = { Switch(checked, null, enabled = enabled) },
            content = { Text(title) },
        )
    }
}

@Composable
internal fun StartupAnimationSetting() {
    val prefs = AppearancePreferences.get(LocalContext.current)
    AppearanceToggle(
        title = stringResource(R.string.appearance_startup_animation),
        summary = stringResource(R.string.appearance_startup_animation_summary),
        checked = prefs.startupAnimation,
        onChange = prefs::updateStartupAnimation,
    )
    AppearanceToggle(
        title = stringResource(R.string.appearance_interface_animation),
        summary = stringResource(R.string.appearance_interface_animation_summary),
        checked = prefs.interfaceAnimation,
        onChange = prefs::updateInterfaceAnimation,
    )
}

@Composable
internal fun AppearanceDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    cancelLabel: String? = null,
    confirmEnabled: Boolean = true,
    onCancel: () -> Unit = onDismiss,
    content: (@Composable () -> Unit)? = null,
) {
    val body: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content?.invoke()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                    if (cancelLabel != null) AppearanceAction(cancelLabel, onCancel)
                    AppearanceAction(confirmLabel, onConfirm, enabled = confirmEnabled)
                }
            }
    }
    when (LocalUiStyle.current) {
        UiStyle.Coui -> {
            val panel: @Composable () -> Unit = {
                content?.invoke()
                DialogButtonBar(
                    negative = cancelLabel?.let { DialogButtonBarAction(it, onClick = onCancel) },
                    positive = DialogButtonBarAction(confirmLabel, enabled = confirmEnabled, onClick = onConfirm),
                )
            }
            if (LocalCouiPageOverlay.current) {
                OverlayDialog(show = true, title = title, onDismissRequest = onDismiss) { panel() }
            } else {
                CouiDialog(show = true, title = title, onDismissRequest = onDismiss) { panel() }
            }
        }
        UiStyle.Miuix -> WindowDialog(show = true, title = title, onDismissRequest = onDismiss) { body() }
        UiStyle.Material -> AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = content,
            confirmButton = { AppearanceAction(confirmLabel, onConfirm, enabled = confirmEnabled) },
            dismissButton = cancelLabel?.let { { AppearanceAction(it, onCancel) } },
        )
    }
}

@Composable
internal fun AppearanceSlider(
    value: Float,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    range: ClosedFloatingPointRange<Float>,
) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> CouiSlider(value, onValueChange = onChange, onValueChangeFinished = onFinish, valueRange = range)
        UiStyle.Miuix -> MiuixSlider(value, onValueChange = onChange, onValueChangeFinished = onFinish, valueRange = range)
        UiStyle.Material -> Slider(value, onValueChange = onChange, onValueChangeFinished = onFinish, valueRange = range)
    }
}

@Composable
internal fun CouiChoicePreference(
    title: String,
    summary: String?,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
) {
    OverlayDropdownPreference(
        title = title, summary = summary, items = items, selectedIndex = selectedIndex,
        enabled = enabled, onSelectedIndexChange = onSelect,
    )
}
