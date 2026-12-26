package com.tricklenet.tv.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.tricklenet.tv.R
import com.tricklenet.tv.data.VideoRepository
import com.tricklenet.tv.ui.HomeActivity

@Volatile
private var sharedPlayer: ExoPlayer? = null

/**
 * Hosts the app's ExoPlayer inside a MediaSessionService so lockscreen, headset,
 * Android TV remote and assistant media controls work even when the Activity is gone.
 *
 * Media3 owns the playback notification and foreground promotion: [addSession] is mandatory,
 * otherwise MediaNotificationManager never starts the service in the foreground and Android
 * kills the app with ForegroundServiceDidNotStartInTimeException.
 *
 * The player is created synchronously via [obtain] so HomeActivity can attach
 * PlayerViews during onCreate without waiting for an asynchronous service bind.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_BACK_15, Bundle.EMPTY))
                .add(SessionCommand(ACTION_FWD_15, Bundle.EMPTY))
                .add(SessionCommand(ACTION_STOP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                .setMediaButtonPreferences(customNotificationButtons())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            val p = sharedPlayer
            when (customCommand.customAction) {
                ACTION_BACK_15 -> if (p != null) {
                    p.seekTo((p.currentPosition - 15_000L).coerceAtLeast(0L))
                }
                ACTION_FWD_15 -> if (p != null) {
                    val limit = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                    p.seekTo((p.currentPosition + 15_000L).coerceAtMost(limit))
                }
                ACTION_STOP -> {
                    p?.pause()
                    p?.clearMediaItems()
                    stopSelf()
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    @UnstableApi
    override fun onCreate() {
        super.onCreate()
        isActive = true
        val player = obtain(applicationContext)
        val openIntent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this, 40, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(PLAYBACK_NOTIF_ID)
            .setChannelId("tv_media_session")
            .setChannelName(R.string.tv_media_session_channel)
            .build()
        // App vector icon (white glyph) works as a status-bar small icon on every OEM.
        provider.setSmallIcon(R.drawable.ic_tv)
        setMediaNotificationProvider(provider)
        val buttons = customNotificationButtons()
        val mediaSession = MediaSession.Builder(this, player)
            .setId("com.tricklenet.tv.playback")
            .setSessionActivity(openPi)
            .setMediaButtonPreferences(buttons)
            .setCustomLayout(buttons)
            .setCallback(sessionCallback)
            .build()
        session = mediaSession
        // Mandatory: registers the notification controller and enables Media3 foreground promotion.
        addSession(mediaSession)
    }

    @UnstableApi
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    @UnstableApi
    override fun onDestroy() {
        isActive = false
        session?.let { removeSession(it) }
        session?.release()
        session = null
        // Release the process-wide player once nothing is attached to it (avoids leaking it
        // forever after the service is destroyed with the Activity already gone).
        if (activityRefs == 0) releaseSharedPlayer()
        super.onDestroy()
    }

    @UnstableApi
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = sharedPlayer
        // Keep playing while playWhenReady (including buffering) so a swipe-away does not kill audio.
        if (p == null || !p.playWhenReady ||
            p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED
        ) {
            pauseAllPlayersAndStopSelf()
        }
    }

    companion object {
        private const val PLAYBACK_NOTIF_ID = 2203
        private const val ACTION_BACK_15 = "com.tricklenet.tv.session.BACK_15"
        private const val ACTION_FWD_15 = "com.tricklenet.tv.session.FWD_15"
        private const val ACTION_STOP = "com.tricklenet.tv.session.STOP"

        @Volatile
        var isActive: Boolean = false
            private set

        /** Number of live HomeActivity instances holding the shared player. */
        @Volatile
        private var activityRefs: Int = 0

        /** HomeActivity calls this in onCreate after [obtain] so the player survives until it dies. */
        fun attachActivity() {
            synchronized(this) { activityRefs++ }
        }

        /** HomeActivity calls this in onDestroy; releases the player if the service is already gone. */
        fun detachActivity() {
            val release = synchronized(this) {
                activityRefs = (activityRefs - 1).coerceAtLeast(0)
                activityRefs == 0 && !isActive
            }
            if (release) releaseSharedPlayer()
        }

        private fun releaseSharedPlayer() {
            synchronized(this) {
                val p = sharedPlayer ?: return
                sharedPlayer = null
                runCatching { p.release() }
            }
        }

        /**
         * Custom notification buttons. Media3 only keeps CommandButtons whose
         * SessionCommand.commandCode == 0, so all custom actions must be built with
         * SessionCommand(action, Bundle.EMPTY) and advertised in onConnect.
         */
        private fun customNotificationButtons(): List<CommandButton> = listOf(
            CommandButton.Builder(CommandButton.ICON_SKIP_BACK_15)
                .setSessionCommand(SessionCommand(ACTION_BACK_15, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_media_rew)
                .setDisplayName("-15s")
                .setSlots(CommandButton.SLOT_BACK)
                .build(),
            CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_15)
                .setSessionCommand(SessionCommand(ACTION_FWD_15, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_media_ff)
                .setDisplayName("+15s")
                .setSlots(CommandButton.SLOT_FORWARD)
                .build(),
            CommandButton.Builder(CommandButton.ICON_STOP)
                .setSessionCommand(SessionCommand(ACTION_STOP, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_menu_close_clear_cancel)
                .setDisplayName("Stop")
                .setSlots(CommandButton.SLOT_OVERFLOW)
                .build(),
        )

        /** Single process-wide player, shared between the Activity and the MediaSessionService. */
        @UnstableApi
        fun obtain(context: Context): ExoPlayer {
            sharedPlayer?.let { return it }
            synchronized(this) {
                sharedPlayer?.let { return it }
                val app = context.applicationContext
                val repo = VideoRepository(app)
                val loadControl = DefaultLoadControl.Builder()
                    // Low-latency start + smaller target buffer so slow/2G streams engage quickly.
                    .setBufferDurationsMs(5_000, 30_000, 1_200, 2_500)
                    .build()
                val player = ExoPlayer.Builder(app)
                    .setLoadControl(loadControl)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(repo.mediaDataSourceFactory()))
                    .build()
                    .apply {
                        if (app.checkSelfPermission(android.Manifest.permission.WAKE_LOCK) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            runCatching { setWakeMode(C.WAKE_MODE_NETWORK) }
                        }
                    }
                sharedPlayer = player
                return player
            }
        }

        /**
         * Start the session service when playback begins. Plain [Context.startService] is used on
         * purpose: startForegroundService() with a bare Intent would leave MediaSessionService
         * without an immediate startForeground() call and crash on Android 8+. Media3 calls
         * startForeground() itself through MediaNotificationManager once the player engages.
         */
        @UnstableApi
        fun start(context: Context) {
            try {
                // Plain startService from a visible Activity: Media3 promotes the service to the
                // foreground itself once playback engages. Swallow background-start rejections.
                @Suppress("DEPRECATION")
                context.startService(Intent(context, PlaybackService::class.java))
            } catch (_: Exception) {
                // Background start not allowed (Android 8+); playback UI will start it next time.
            }
        }
    }
}
