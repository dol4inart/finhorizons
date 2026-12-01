package dev.finhorizons

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.ui.FinHorizonsApp
import dev.finhorizons.ui.PlatformActions

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyHighRefreshRate()
        val backupDir = getExternalFilesDir("backups")?.absolutePath
            ?: filesDir.resolve("backups").absolutePath
        val platform = PlatformActions(this, AndroidDatabaseFactory.DEFAULT_NAME, backupDir)
        setContent {
            FinHorizonsApp({ platform.initialRepoAsync() }, platform)
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate()
    }

    private fun applyHighRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val display = windowManager.defaultDisplay ?: return
        val current = display.mode
        val modes = display.supportedModes
        val sameResolution = modes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        val candidates: List<android.view.Display.Mode> = if (sameResolution.isNotEmpty()) sameResolution else modes.toList()
        val best = candidates.maxByOrNull { it.refreshRate } ?: return
        val attrs = window.attributes
        if (attrs.preferredDisplayModeId != best.modeId) {
            window.attributes = attrs.apply {
                preferredDisplayModeId = best.modeId
                @Suppress("DEPRECATION")
                preferredRefreshRate = best.refreshRate
            }
        }
    }
}
