package com.github.idemichaela.hoppelauto

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.github.idemichaela.hoppelauto.ui.GameView
import com.github.idemichaela.hoppelauto.ui.ParentPanel

/** Einzige Activity: verbindet Spielstand, Töne und Spielfläche und kümmert sich um Vollbild und „Zurück“. */
class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var game: GameView
    private var parents: ParentPanel? = null
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        chooseOrientation()
        game = GameView(this).also {
            it.onParents = ::showParents
            it.onScreenChanged = ::updateBack
        }
        root = FrameLayout(this).apply { addView(game) }
        setContentView(root)
        hideSystemBars()
        game.covered = false
        game.openFirst()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        chooseOrientation()
        game.deviceChanged()
        if (parents?.upToDate == false) {
            closeParents()
            showParents()
        }
    }

    /** Handys immer quer. Tablets und aufgeklappte Geräte darf man halten, wie man will; beim Auf- und Zuklappen neu entscheiden. */
    private fun chooseOrientation() {
        requestedOrientation = if (resources.configuration.smallestScreenWidthDp < LARGE_SCREEN_DP) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun showParents() {
        if (parents != null) return
        game.covered = true
        parents = ParentPanel(this, game, ::closeParents).also {
            root.addView(it.view)
            it.shown()
        }
        updateBack()
    }

    private fun closeParents() {
        root.removeView(parents?.view)
        parents = null
        game.covered = false
        updateBack()
    }

    /** Führt „Zurück“ innerhalb der App irgendwohin? Im Menü beendet es die App wie üblich. */
    private val canGoBack get() = parents != null || !game.inMenu

    private fun goBack() = if (parents != null) closeParents() else game.openMenu()

    private fun updateBack() {
        if (Build.VERSION.SDK_INT < 33) return
        val current = backCallback
        if (canGoBack && current == null) {
            backCallback = OnBackInvokedCallback(::goBack).also {
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it)
            }
        } else if (!canGoBack && current != null) {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(current)
            backCallback = null
        }
    }

    @SuppressLint("GestureBackNavigation") // Ab Android 13 übernimmt backCallback
    @Deprecated("Nur noch für Android 12 und älter")
    override fun onBackPressed() {
        @Suppress("DEPRECATION")
        if (canGoBack) goBack() else super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    @Suppress("DEPRECATION") // Die alten Aufrufe braucht es für Android 8 bis 14
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    override fun onResume() {
        super.onResume()
        game.resume()
    }

    override fun onPause() {
        game.pause()
        super.onPause()
    }

    override fun onDestroy() {
        game.sounds.release()
        super.onDestroy()
    }

    private companion object {
        /** Ab dieser kürzeren Seite gilt ein Bildschirm bei Android als groß. */
        const val LARGE_SCREEN_DP = 600
    }
}
