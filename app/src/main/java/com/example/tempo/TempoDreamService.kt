package com.example.tempo

import android.service.dreams.DreamService

class TempoDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val prefs = getSharedPreferences(ChessRepository.PREFS, MODE_PRIVATE)
        isInteractive = false
        isFullscreen = true
        isScreenBright = prefs.getBoolean("bright", false)
        window?.let {
            val attributes = it.attributes
            attributes.screenOrientation = MainActivity.orientation(prefs)
            it.attributes = attributes
        }
        setContentView(ReplayView(this))
    }
}
