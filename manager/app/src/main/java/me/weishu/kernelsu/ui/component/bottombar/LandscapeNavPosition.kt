package me.weishu.kernelsu.ui.component.bottombar

internal enum class LandscapeNavPosition(val preference: String) {
    Side("side"), Top("top"), Bottom("bottom");

    fun next(): LandscapeNavPosition = entries[(ordinal + 1) % entries.size]

    companion object {
        fun restore(saved: String?, legacyTop: Boolean): LandscapeNavPosition =
            entries.firstOrNull { it.preference == saved } ?: if (legacyTop) Top else Side
    }
}
