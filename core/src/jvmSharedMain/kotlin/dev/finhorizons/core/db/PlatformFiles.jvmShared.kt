package dev.finhorizons.core.db

import java.io.File
import java.time.Instant

actual object PlatformFiles {
    actual fun copyFile(srcPath: String, dstPath: String) {
        File(srcPath).copyTo(File(dstPath), overwrite = true)
    }

    actual fun fileExists(path: String): Boolean = File(path).exists()

    actual fun ensureDir(path: String) {
        File(path).mkdirs()
    }

    actual fun nowIso(): String = Instant.now().toString()

    actual fun writeBytesAtomic(path: String, bytes: ByteArray) {
        val tmp = File("$path.tmp")
        tmp.writeBytes(bytes)
        val dst = File(path)
        if (dst.exists()) dst.delete()
        tmp.renameTo(dst)
    }

    actual fun readBytes(path: String): ByteArray = File(path).readBytes()
}
