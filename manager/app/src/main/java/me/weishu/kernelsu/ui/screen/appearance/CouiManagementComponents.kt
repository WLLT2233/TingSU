package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.R

@Composable
internal fun CouiManagementSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
) {
    val field = rememberTextFieldState(query)
    val change = rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (field.text.toString() != query) field.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { change.value(it) }
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TextField(
            state = field, modifier = Modifier.weight(1f), label = label,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        if (field.text.isNotEmpty()) {
            AppearanceIconButton(Icons.Rounded.Close, stringResource(R.string.management_clear_search)) {
                field.setTextAndPlaceCursorAtEnd("")
            }
        }
    }
}

@Composable
internal fun CouiStatusTag(label: String, color: Color = COUITheme.colorScheme.primary) {
    Text(
        label,
        modifier = Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = color, style = COUITheme.textStyles.bodyS, fontWeight = FontWeight.Medium,
    )
}

@Composable
internal fun CouiManagementNotice(text: String) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        Text(
            text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            color = COUITheme.colorScheme.labelSecondary, style = COUITheme.textStyles.bodyS,
        )
    }
}
