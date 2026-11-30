package dev.finhorizons.core.db

expect object PlatformFiles {
    fun copyFile(srcPath: String, dstPath: String)
    fun fileExists(path: String): Boolean
    fun ensureDir(path: String)
    fun nowIso(): String
    fun writeBytesAtomic(path: String, bytes: ByteArray)
    fun readBytes(path: String): ByteArray
}
