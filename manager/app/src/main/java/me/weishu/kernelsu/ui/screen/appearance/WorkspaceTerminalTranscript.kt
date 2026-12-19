package me.weishu.kernelsu.ui.screen.appearance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

private val terminalEscape = Regex("\u001b(?:\\[([0-?]*[ -/]*)?([@-~])|\\][^\u0007\u001b]*(?:\u0007|\u001b\\\\))|[\u0000-\u0008\u000B-\u001F]")
private val terminalPalette = intArrayOf(
    0x202020, 0xcd5c5c, 0x64cb74, 0xdac46f, 0x6386d8, 0xc980d9, 0x6fc9cb, 0xd1d1d1,
    0x8a8a8a, 0xff7373, 0x91f39e, 0xffe688, 0x9fb7ff, 0xf4abff, 0x9ffaff, 0xffffff,
)

private fun terminalIndexedColor(index: Int): Color = when (index) {
    in 0..15 -> Color(terminalPalette[index] or 0xff000000.toInt())
    in 16..231 -> {
        val cube = index - 16
        fun level(component: Int) = if (component == 0) 0 else 55 + 40 * component
        Color(level(cube / 36), level(cube / 6 % 6), level(cube % 6))
    }
    in 232..255 -> Color(8 + 10 * (index - 232), 8 + 10 * (index - 232), 8 + 10 * (index - 232))
    else -> Color.Unspecified
}

// Basic ANSI colors and clear-screen for line-oriented output, not a terminal screen emulator.
internal fun workspaceTerminalTranscript(raw: String) = buildAnnotatedString {
    val matches = terminalEscape.findAll(raw).toList()
    val start = matches.lastOrNull { it.value == "\u001b[2J" || it.value == "\u001b[3J" }?.range?.last?.plus(1) ?: 0
    var color = Color.Unspecified
    var pos = start
    fun emit(end: Int) {
        val from = length
        append(raw.substring(pos, end))
        if (color != Color.Unspecified && length > from) addStyle(SpanStyle(color = color), from, length)
    }
    for (match in matches) {
        if (match.range.first < start) continue
        emit(match.range.first)
        pos = match.range.last + 1
        if (match.groupValues[2] != "m") continue
        val codes = match.groupValues[1].split(';')
        var index = 0
        while (index < codes.size) {
            when (val code = codes[index].ifEmpty { "0" }.toIntOrNull() ?: -1) {
                0, 39 -> color = Color.Unspecified
                in 30..37 -> color = terminalIndexedColor(code - 30)
                in 90..97 -> color = terminalIndexedColor(code - 90 + 8)
                38, 48 -> when (codes.getOrNull(index + 1)) {
                    "5" -> {
                        if (code == 38) color = terminalIndexedColor(codes.getOrNull(index + 2)?.toIntOrNull() ?: -1)
                        index += 2
                    }
                    "2" -> {
                        val rgb = (2..4).mapNotNull { codes.getOrNull(index + it)?.toIntOrNull()?.takeIf { v -> v in 0..255 } }
                        if (code == 38 && rgb.size == 3) color = Color(rgb[0], rgb[1], rgb[2])
                        index += 4
                    }
                }
            }
            index++
        }
    }
    emit(raw.length)
}
