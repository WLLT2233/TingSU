package me.weishu.kernelsu.data.model

enum class ManagerUpdateChannel(val preferenceValue: String) {
    Release("release"),
    Beta("beta");

    companion object {
        const val RELEASE_PACKAGE = "ft.ting"

        fun fromPreference(value: String?, default: ManagerUpdateChannel = Release): ManagerUpdateChannel =
            entries.firstOrNull { it.preferenceValue == value } ?: default
    }
}
