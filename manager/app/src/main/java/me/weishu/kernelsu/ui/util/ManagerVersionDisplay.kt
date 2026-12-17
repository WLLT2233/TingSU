package me.weishu.kernelsu.ui.util

import me.weishu.kernelsu.BuildConfig

internal val tingSuReleaseTag = Regex("""(v[0-9]+\.[0-9]+\.[0-9]+-[0-9]{3,}-)([0-9a-f]{12,40})""")

internal fun String.toManagerDisplayVersion(abbrevLength: Int = BuildConfig.GIT_ABBREV_LENGTH): String {
    val (version, revision) = tingSuReleaseTag.matchEntire(this)?.destructured ?: return this
    return version + revision.take(abbrevLength)
}
