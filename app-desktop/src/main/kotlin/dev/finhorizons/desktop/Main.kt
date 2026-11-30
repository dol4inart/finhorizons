package dev.finhorizons.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import dev.finhorizons.ui.FinHorizonsApp
import dev.finhorizons.ui.PlatformActions
import java.io.File

fun main() = application {
    val home = File(System.getProperty("user.home"), ".finhorizons")
    home.mkdirs()
    val dbPath = File(home, "finhorizons.db").absolutePath
    val backupDir = File(home, "backups").absolutePath
    val platform = PlatformActions(dbPath, backupDir)
    Window(onCloseRequest = ::exitApplication, title = "Финансовые горизонты") {
        FinHorizonsApp(platform.initialRepo(), platform)
    }
}
