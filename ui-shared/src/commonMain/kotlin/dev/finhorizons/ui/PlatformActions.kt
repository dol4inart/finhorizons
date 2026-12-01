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
}
