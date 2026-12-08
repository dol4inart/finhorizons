package dev.finhorizons.ui

import dev.finhorizons.core.repo.CoreRepository

expect class PlatformActions {
    suspend fun initialRepoAsync(): CoreRepository
    fun shareBytes(bytes: ByteArray, fileName: String, mimeType: String)
    suspend fun pickBytes(mimeType: String): Pair<String, ByteArray>?
    fun currentDbPath(): String
    fun defaultBackupDir(): String
    fun closeDatabase()
    fun reopenDatabase(): CoreRepository
    fun chooseBackupFolder(onPicked: (String?) -> Unit)
    fun backupNow(keepCopies: Int, keepDays: Int): Boolean
    fun hasBackupFolder(): Boolean
    fun scheduledBackupSupported(): Boolean
    fun scheduleBackups(everyDays: Int, atTime: String)
    fun cancelScheduledBackups()
    fun biometricAvailable(): Boolean
    fun authenticateBiometric(onResult: (Boolean) -> Unit)
    fun quickWidgetSupported(): Boolean
    fun writeArchiveFiles(xlsxBytes: ByteArray): Boolean
    fun setStatusBarIconsDark(dark: Boolean)
    suspend fun fetchLatestUpdate(): UpdateInfo?
    fun installUpdate(info: UpdateInfo, onProgress: (Int) -> Unit, onError: (String) -> Unit)
}

data class UpdateInfo(val version: String, val apkUrl: String, val notes: String = "")
