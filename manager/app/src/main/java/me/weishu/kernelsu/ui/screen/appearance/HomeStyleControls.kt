package me.weishu.kernelsu.ui.screen.appearance

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingSingleFilePicker
import kotlin.math.roundToInt

@Composable
internal fun HomeLayoutControls(prefs: AppearancePreferences) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.appearance_home_style)
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceChoice(title, summary = stringResource(prefs.homeLayout.label), onClick = { editing = true })
    }
    if (editing) AppearanceDialog(
        title = title,
        onDismiss = { editing = false },
        confirmLabel = stringResource(R.string.close),
        onConfirm = { editing = false },
        content = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                HomeLayout.entries.forEach { layout ->
                    AppearanceChoice(
                        title = stringResource(layout.label),
                        summary = stringResource(when (layout) {
                            HomeLayout.TingSu -> R.string.home_layout_tingsu_summary
                            HomeLayout.Circle -> R.string.home_layout_circle_summary
                            HomeLayout.Grid -> R.string.home_layout_grid_summary
                            HomeLayout.Focus -> R.string.home_layout_focus_summary
                            HomeLayout.Dashboard -> R.string.home_layout_dashboard_summary
                            HomeLayout.Stats -> R.string.home_layout_stats_summary
                            HomeLayout.Custom -> R.string.home_layout_custom_summary
                        }),
                    ) {
                        prefs.updateHomeLayout(layout)
                        editing = false
                    }
                }
            }
        },
    )
    if (prefs.homeLayout == HomeLayout.Custom) CustomHomeEditor(prefs)
}

@Composable
private fun CustomHomeEditor(prefs: AppearancePreferences) {
    val active = prefs.customHomeCards
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceCopy(stringResource(R.string.home_layout_custom_summary), Modifier.padding(12.dp))
        AppearanceToggle(stringResource(R.string.home_custom_columns), prefs.customHomeColumns, prefs::updateCustomHomeColumns)
        active.forEachIndexed { index, card ->
            AppearanceCopy(stringResource(card.label), Modifier.padding(horizontal = 12.dp), title = true)
            FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppearanceAction(stringResource(R.string.home_custom_up), {
                    prefs.updateCustomHomeCards(active.toMutableList().apply { add(index - 1, removeAt(index)) })
                }, enabled = index > 0)
                AppearanceAction(stringResource(R.string.home_custom_down), {
                    prefs.updateCustomHomeCards(active.toMutableList().apply { add(index + 1, removeAt(index)) })
                }, enabled = index < active.lastIndex)
                if (card != CustomHomeCard.Status) {
                    AppearanceAction(stringResource(R.string.home_custom_remove), { prefs.updateCustomHomeCards(active - card) })
                }
            }
        }
        CustomHomeCard.entries.filterNot { it in active }.forEach { card ->
            AppearanceChoice(stringResource(R.string.home_custom_add, stringResource(card.label)), onClick = {
                prefs.updateCustomHomeCards(active + card)
            })
        }
    }
}

@Composable
internal fun StatusBackgroundControls(prefs: AppearancePreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val picker = rememberFloatingSingleFilePicker(R.string.home_status_background, ImportFileType.Wallpaper) { uri ->
        if (importing) return@rememberFloatingSingleFilePicker
        importing = true
        scope.launch {
            var imported: String? = null
            try {
                withContext(Dispatchers.IO) { imported = runCatching { importHomeBackground(context, uri) }.getOrNull() }
                val filename = imported
                if (filename == null) {
                    Toast.makeText(context, R.string.appearance_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    val old = prefs.statusBackground
                    prefs.updateStatusBackground(filename)
                    imported = null
                    if (old != null) withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, old).delete() }
                }
            } finally {
                imported?.let { unused -> withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, unused).delete() } }
                importing = false
            }
        }
    }
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceChoice(stringResource(R.string.home_status_background), enabled = !importing,
            summary = stringResource(R.string.home_status_background_summary), onClick = picker)
        prefs.statusBackground?.let { filename ->
            Column(Modifier.padding(horizontal = 12.dp)) {
                AppearanceCopy(stringResource(R.string.home_status_background_dim))
                AppearanceSlider(
                    value = prefs.statusBackgroundDim,
                    range = 0.25f..0.85f,
                    onChange = { prefs.updateStatusBackgroundDim(it, persist = false) },
                    onFinish = { prefs.updateStatusBackgroundDim(prefs.statusBackgroundDim) },
                )
                AppearanceAction(stringResource(R.string.appearance_title_clear), {
                    prefs.updateStatusBackground(null)
                    scope.launch(Dispatchers.IO + NonCancellable) { appearanceImage(context, filename).delete() }
                }, enabled = !importing)
            }
        }
    }
}

@Composable
internal fun HomeTitleControls(prefs: AppearancePreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val image = prefs.homeTitleImage
    val picker = rememberFloatingSingleFilePicker(R.string.appearance_title_choose, ImportFileType.Wallpaper) { uri ->
        if (importing) return@rememberFloatingSingleFilePicker
        importing = true
        scope.launch {
            var newFile: String? = null
            var saved = false
            try {
                withContext(Dispatchers.IO) {
                    newFile = runCatching { importHomeBackground(context, uri) }.getOrNull()
                }
                val filename = newFile
                if (filename == null) {
                    Toast.makeText(context, R.string.appearance_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    val previous = prefs.homeTitleImage
                    prefs.updateHomeTitleImage(previous.copy(filename = filename, enabled = true))
                    saved = true
                    previous.filename?.let {
                        withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, it).delete() }
                    }
                }
            } finally {
                val unused = newFile
                if (!saved && unused != null) {
                    withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, unused).delete() }
                }
                importing = false
            }
        }
    }
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceToggle(
            title = stringResource(R.string.appearance_title_image),
            checked = image.enabled,
            enabled = image.filename != null && !importing,
            onChange = { prefs.updateHomeTitleImage(prefs.homeTitleImage.copy(enabled = it)) },
            summary = stringResource(R.string.appearance_title_image_summary),
        )
        AppearanceChoice(
            title = stringResource(R.string.appearance_title_choose),
            enabled = !importing,
            onClick = picker,
        )
        if (image.enabled && image.filename != null) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                TitleImageSlider(prefs, R.string.appearance_title_day_opacity, image.dayOpacity) { copy(dayOpacity = it) }
                TitleImageSlider(prefs, R.string.appearance_title_night_opacity, image.nightOpacity) { copy(nightOpacity = it) }
                TitleImageSlider(prefs, R.string.appearance_title_dim, image.dim) { copy(dim = it) }
                TitleImageSlider(prefs, R.string.appearance_title_offset, image.offset, isOffset = true) { copy(offset = it) }
            }
        }
        if (image.filename != null) {
            AppearanceAction(stringResource(R.string.appearance_title_clear), enabled = !importing, onClick = {
                val filename = prefs.homeTitleImage.filename
                prefs.updateHomeTitleImage(HomeTitleImage())
                if (filename != null) scope.launch(Dispatchers.IO + NonCancellable) {
                    appearanceImage(context, filename).delete()
                }
            })
        }
    }
}

@Composable
private fun TitleImageSlider(
    prefs: AppearancePreferences,
    label: Int,
    value: Float,
    isOffset: Boolean = false,
    update: HomeTitleImage.(Float) -> HomeTitleImage,
) {
    val amount = if (isOffset) value.roundToInt() else (value * 100f).roundToInt()
    AppearanceCopy(stringResource(label, amount), Modifier.padding(top = 6.dp))
    AppearanceSlider(
        value = value,
        range = if (isOffset) -200f..200f else 0f..1f,
        onChange = { prefs.updateHomeTitleImage(prefs.homeTitleImage.update(it), persist = false) },
        onFinish = { prefs.updateHomeTitleImage(prefs.homeTitleImage) },
    )
}
