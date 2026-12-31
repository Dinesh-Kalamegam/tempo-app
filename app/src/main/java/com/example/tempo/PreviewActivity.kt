package com.example.tempo

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class PreviewActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        requestedOrientation = MainActivity.orientation(getSharedPreferences(ChessRepository.PREFS, MODE_PRIVATE))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(ReplayView(this, intent.getStringExtra(EXTRA_GAME)))
    }

    companion object {
        const val EXTRA_GAME = "game"
    }
}
