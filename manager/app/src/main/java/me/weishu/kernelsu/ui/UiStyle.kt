package me.weishu.kernelsu.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** User-facing style; unported screens continue to use the existing Miuix layout in COUI. */
enum class UiStyle(val value: String, val label: String, val compatibilityMode: UiMode) {
    Coui("coui", "COUI", UiMode.Miuix),
    Miuix("miuix", "Miuix", UiMode.Miuix),
    Material("material", "Material", UiMode.Material);

    companion object {
        val Default = Miuix
        fun fromValue(value: String?) = entries.firstOrNull { it.value == value } ?: Default
    }
}

val LocalUiStyle = staticCompositionLocalOf { UiStyle.Default }
