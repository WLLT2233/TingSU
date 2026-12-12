package me.weishu.kernelsu.ui.screen.appearance

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import kotlin.math.roundToInt

@Composable
internal fun HomeDisplayControls(prefs: AppearancePreferences) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceCopy(stringResource(R.string.appearance_home_display), Modifier.padding(16.dp), title = true)
        HomeDisplayItem.entries.forEach { item ->
            AppearanceToggle(
                title = appearanceLabel(item.title),
                checked = item in prefs.homeDisplay,
                onChange = { prefs.setHomeDisplay(item, it) },
                summary = if (item == HomeDisplayItem.ModuleCount) stringResource(R.string.appearance_module_count_summary) else null,
            )
        }
        AppearanceToggle(
            title = appearanceLabel(R.string.appearance_hide_notices),
            checked = prefs.hideNotices,
            onChange = prefs::updateHideNotices,
            summary = stringResource(R.string.appearance_hide_notices_summary),
        )
        AppearanceToggle(stringResource(R.string.appearance_compact_home), prefs.compactHome, prefs::updateCompactHome)
        AppearanceAction(stringResource(R.string.appearance_reset_home_layout), prefs::resetHomeLayout)
    }
}

@Composable
internal fun HomeBackgroundControls(prefs: AppearancePreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || importing) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            var imported: String? = null
            var committed = false
            try {
                withContext(Dispatchers.IO) {
                    imported = runCatching { importHomeBackground(context, uri) }.getOrNull()
                }
                val filename = imported
                if (filename != null) {
                    val previous = prefs.homeBackground
                    prefs.updateHomeBackground(filename)
                    committed = true
                    if (previous != null) withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, previous).delete() }
                } else {
                    Toast.makeText(context, R.string.appearance_import_failed, Toast.LENGTH_SHORT).show()
                }
            } finally {
                val unused = imported
                if (unused != null && !committed) withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, unused).delete() }
                importing = false
            }
        }
    }
    AppearancePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(stringResource(R.string.appearance_home_background), title = true)
            AppearanceCopy(stringResource(R.string.appearance_home_background_summary))
            if (prefs.homeBackground != null) {
                AppearanceCopy(stringResource(R.string.appearance_background_strength, (prefs.homeBackgroundStrength * 100).roundToInt()))
                val onChange: (Float) -> Unit = { prefs.setHomeBackgroundStrength(it) }
                val onFinish = { prefs.setHomeBackgroundStrength(prefs.homeBackgroundStrength, persist = true) }
                AppearanceSlider(prefs.homeBackgroundStrength, onChange, onFinish, 0.1f..1f)
                AppearanceToggle(stringResource(R.string.appearance_background_fit), prefs.fitHomeBackground,
                    prefs::setBackgroundFit, summary = stringResource(R.string.appearance_background_fit_summary))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppearanceAction(stringResource(R.string.appearance_choose_background), enabled = !importing, onClick = {
                    pickImage.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                })
                if (prefs.homeBackground != null) AppearanceAction(
                    stringResource(R.string.appearance_remove_background),
                    enabled = !importing,
                    onClick = {
                        val previous = prefs.homeBackground ?: return@AppearanceAction
                        prefs.updateHomeBackground(null)
                        scope.launch(Dispatchers.IO) { appearanceImage(context, previous).delete() }
                    },
                )
            }
        }
    }
}
