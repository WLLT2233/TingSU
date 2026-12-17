plugins {
    alias(libs.plugins.agp.app) apply false
    alias(libs.plugins.kotlin) apply false
    alias(libs.plugins.compose.compiler) apply false
}

extra["androidMinSdkVersion"] = 31
extra["androidTargetSdkVersion"] = 37
extra["androidCompileSdkVersion"] = 37
extra["androidCompileSdkVersionMinor"] = 2
extra["androidBuildToolsVersion"] = "37.0.0"
extra["androidCompileNdkVersion"] = libs.versions.ndk.get()
extra["androidSourceCompatibility"] = JavaVersion.VERSION_21
extra["androidTargetCompatibility"] = JavaVersion.VERSION_21
extra["managerVersionCode"] = getVersionCode()
extra["managerVersionName"] = getVersionName()

fun getGitCommitCount(): Int {
    return gitOutput("rev-list", "--count", "HEAD").toInt()
}

fun gitOutput(vararg arguments: String): String {
    return providers.exec {
        workingDir(layout.projectDirectory.dir(".."))
        commandLine("git", *arguments)
    }.standardOutput.asText.get().trim()
}

fun getVersionCode(): Int {
    val commitCount = getGitCommitCount()
    return 30000 + commitCount
}

fun getVersionName(): String {
    val version = providers.environmentVariable("TINGSU_VERSION_NAME").orNull?.takeIf { it.isNotBlank() }
        ?: providers.fileContents(layout.projectDirectory.file("../kernel/TINGSU_VERSION")).asText.get().trim()
            .let { "$it-${gitOutput("rev-parse", "--short", "HEAD")}" }
    require(Regex("v[0-9]+\\.[0-9]+\\.[0-9]+-[1-9][0-9]*-[0-9a-f]{4,40}").matches(version) &&
        gitOutput("rev-parse", "HEAD").startsWith(version.substringAfterLast('-'))) {
        "Invalid TingSu version for this checkout: $version"
    }
    return version
}
