package me.weishu.kernelsu.data.model

enum class ManagerUpdateChannel(val preferenceValue: String) {
    Release("release"),
    Beta("beta");

    companion object {
        fun fromPreference(value: String?): ManagerUpdateChannel =
            entries.firstOrNull { it.preferenceValue == value } ?: Release
    }
}
