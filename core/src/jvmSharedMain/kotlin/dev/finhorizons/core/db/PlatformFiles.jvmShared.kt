package dev.finhorizons.core.db

import java.io.File

actual object PlatformFiles {
    actual fun copyFile(srcPath: String, dstPath: String) {
        File(srcPath).copyTo(File(dstPath), overwrite = true)
    }

    actual fun fileExists(path: String): Boolean = File(path).exists()

    actual fun ensureDir(path: String) {
        File(path).mkdirs()
    }
}
