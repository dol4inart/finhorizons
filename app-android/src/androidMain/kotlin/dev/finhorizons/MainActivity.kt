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
            FinHorizonsApp(platform.initialRepo(), platform)
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate()
    }

    private fun applyHighRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mode = windowManager.defaultDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
            if (mode != null) {
                window.attributes = window.attributes.apply { preferredDisplayModeId = mode.modeId }
            }
        }
    }
}
