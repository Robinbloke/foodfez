package com.foodfez.app.data

import com.foodfez.app.BuildConfig

object AppInfo {
    /** Always matches the Gradle [versionName] for this build. */
    val VERSION: String = BuildConfig.VERSION_NAME
    const val BACKUP_MARKER_FILE = "brainfez.txt"
    const val BACKUP_MARKER_ID = "brainfez"
}
