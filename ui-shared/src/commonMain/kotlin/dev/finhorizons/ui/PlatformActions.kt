package dev.finhorizons.ui

import dev.finhorizons.core.repo.CoreRepository

expect class PlatformActions {
    suspend fun initialRepoAsync(passphrase: String? = null): CoreRepository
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
    fun isDbEncrypted(): Boolean
    fun canEncryptDb(): Boolean
    fun dbEncrypted(): Boolean
    fun hasMasterWrap(): Boolean
    fun setDbEncryption(enabled: Boolean, pin: String): Boolean
    fun rekeyDb(newPin: String)
    fun rewrapMaster(masterKey: String)
    fun clearPinWrap()
    fun syncEncryptionState()
    fun importEncryptedDb(bytes: ByteArray): Boolean
}
