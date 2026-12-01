package dev.finhorizons

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.ui.FinHorizonsApp
import dev.finhorizons.ui.PlatformActions

class MainActivity : ComponentActivity() {
    private val frameCallback = object : Choreographer.FrameCallback {
        private var last = 0L
        override fun doFrame(frameTimeNanos: Long) {
            if (last != 0L) {
                val ms = (frameTimeNanos - last) / 1_000_000
                if (ms > 50) Log.w("FinHorizonsPerf", "long frame: ${ms}ms")
            }
            last = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Choreographer.getInstance().postFrameCallback(frameCallback)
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

    override fun onDestroy() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDestroy()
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
