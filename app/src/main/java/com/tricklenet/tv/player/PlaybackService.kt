package com.tricklenet.tv.player

import android.app.Service
import android.content.Intent
import android.os.IBinder

class PlaybackService : Service() {
    private var exoPlayer = null

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()
    }
}
