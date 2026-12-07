package dev.finhorizons

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.ui.AppInfo
import dev.finhorizons.ui.AppLog
import dev.finhorizons.ui.FinHorizonsApp
import dev.finhorizons.ui.PlatformActions
import dev.finhorizons.ui.UiBackState

class MainActivity : FragmentActivity() {
    private var lastBackMs = 0L

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = handleBack()
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        private var last = 0L
        override fun doFrame(frameTimeNanos: Long) {
            if (last != 0L) {
                val ms = (frameTimeNanos - last) / 1_000_000
                if (ms > 50) {
                    Log.w("FinHorizonsPerf", "long frame: ${ms}ms")
                    AppLog.add("long frame: ${ms}ms")
                }
            }
            last = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogStore.install(this)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            LogStore.writeCrash(this, e, AppLog.dump())
            defaultHandler?.uncaughtException(t, e)
        }
        Choreographer.getInstance().postFrameCallback(frameCallback)
        AppLog.add("app start v${AppInfo.VERSION}")
        applyHighRefreshRate()
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { _, insets ->
            UiBackState.imeOpen = insets.isVisible(WindowInsetsCompat.Type.ime())
            insets
        }
        onBackPressedDispatcher.addCallback(backCallback)
        val backupDir = getExternalFilesDir("backups")?.absolutePath
            ?: filesDir.resolve("backups").absolutePath
        val platform = PlatformActions(this, AndroidDatabaseFactory.DEFAULT_NAME, backupDir)
        setContent {
            FinHorizonsApp({ platform.initialRepoAsync() }, platform)
        }
    }

    private fun handleBack() {
        when {
            UiBackState.imeOpen -> {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
            }
            UiBackState.dialogClose != null -> UiBackState.dialogClose?.invoke()
            UiBackState.subPageOpen -> UiBackState.closeSubPage?.invoke()
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackMs < 2000L) {
                    moveTaskToBack(true)
                } else {
                    lastBackMs = now
                    Toast.makeText(this, getString(R.string.press_again_to_exit), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate()
        UiBackState.onResume?.invoke()
    }

    override fun onStop() {
        UiBackState.onExit?.invoke()
        super.onStop()
    }

    override fun onDestroy() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        backCallback.remove()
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
