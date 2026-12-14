package me.weishu.kernelsu.ui.screen.appearance

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingSingleFilePicker
import java.io.File
import java.io.IOException

internal class AppearanceFont(private val context: Context) {
    private val file = File(context.filesDir, "appearance-font")
    private val edits = Mutex()

    var family by mutableStateOf(runCatching { loadFont(file) }.getOrNull())
        private set

    var editing by mutableStateOf(false)
        private set

    suspend fun import(uri: Uri): Boolean = edit {
        val pending = File.createTempFile("appearance-font-", ".tmp", context.filesDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                pending.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0
                    while (true) {
                        val length = input.read(buffer)
                        if (length == -1) break
                        total += length
                        require(total <= MAX_FONT_BYTES)
                        output.write(buffer, 0, length)
                    }
                }
            } ?: throw IOException("Could not open the font")
            val imported = requireNotNull(loadFont(pending))
            if (!pending.renameTo(file)) throw IOException("Could not save the font")
            imported
        } finally {
            pending.delete()
        }
    }

    suspend fun reset(): Boolean = edit {
        if (file.exists() && !file.delete()) throw IOException("Could not remove the font")
        null
    }

    private suspend fun edit(action: () -> FontFamily?): Boolean = edits.withLock {
        // Finish updating the theme if changing the font disposes the settings page.
        withContext(NonCancellable) {
            editing = true
            try {
                family = withContext(Dispatchers.IO) { action() }
                true
            } catch (_: IOException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: SecurityException) {
                false
            } finally {
                editing = false
            }
        }
    }

    private fun loadFont(file: File): FontFamily? =
        if (file.isFile) Typeface.Builder(file).build()?.let { FontFamily(it) } else null

    private companion object {
        const val MAX_FONT_BYTES = 32 * 1024 * 1024
    }
}

@Composable
internal fun AppearanceFontControls(font: AppearanceFont) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun showError() {
        Toast.makeText(context, R.string.appearance_font_error, Toast.LENGTH_SHORT).show()
    }
    val importFont = rememberFloatingSingleFilePicker(R.string.appearance_font_choose, ImportFileType.Font) { uri ->
        scope.launch { if (!font.import(uri)) showError() }
    }
    AppearancePanel {
        AppearanceChoice(
            title = stringResource(R.string.appearance_font_choose),
            summary = stringResource(R.string.appearance_font_summary),
            enabled = !font.editing,
            onClick = importFont,
        )
        if (font.family != null) {
            AppearanceChoice(
                title = stringResource(R.string.appearance_font_reset),
                enabled = !font.editing,
                onClick = { scope.launch { if (!font.reset()) showError() } },
            )
        }
    }
}
