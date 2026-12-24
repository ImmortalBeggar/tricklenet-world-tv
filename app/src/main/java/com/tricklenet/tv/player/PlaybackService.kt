package com.tricklenet.tv.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.ui.PlayerNotificationManager
import com.tricklenet.tv.R
import com.tricklenet.tv.data.VideoRepository
import com.tricklenet.tv.ui.HomeActivity

@Volatile
private var sharedPlayer: ExoPlayer? = null

/**
 * Hosts the app's ExoPlayer inside a MediaSessionService so lockscreen, headset,
 * Android TV remote and assistant media controls work even when the Activity is gone.
 *
 * The player is created synchronously via [obtain] so HomeActivity can attach
 * PlayerViews during onCreate without waiting for an asynchronous service bind.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var notificationManager: PlayerNotificationManager? = null
    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val p = sharedPlayer ?: return
            when (intent?.action) {
                ACTION_BACK_15 -> p.seekTo((p.currentPosition - 15_000L).coerceAtLeast(0L))
                ACTION_FWD_15 -> p.seekTo((p.currentPosition + 15_000L).coerceAtMost(
                    if (p.duration > 0) p.duration else Long.MAX_VALUE
                ))
                ACTION_STOP -> { p.pause(); p.clearMediaItems(); stopSelf() }
            }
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
        val filter = IntentFilter().apply {
            addAction(ACTION_BACK_15); addAction(ACTION_FWD_15); addAction(ACTION_STOP)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(actionReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(actionReceiver, filter)
        }
        fun actionPi(action: String, req: Int): PendingIntent = PendingIntent.getBroadcast(
            this, req, Intent(action).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val actions = mapOf(
            ACTION_BACK_15 to NotificationCompat.Action(
                android.R.drawable.ic_media_rew, "-15s", actionPi(ACTION_BACK_15, 41)
            ),
            ACTION_FWD_15 to NotificationCompat.Action(
                android.R.drawable.ic_media_ff, "+15s", actionPi(ACTION_FWD_15, 42)
            ),
            ACTION_STOP to NotificationCompat.Action(
                android.R.drawable.ic_menu_close_clear_cancel, "Stop", actionPi(ACTION_STOP, 43)
            )
        )
        val mediaSession = MediaSession.Builder(this, player)
            .setId("com.tricklenet.tv.playback")
            .setSessionActivity(openPi)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult =
                    MediaSession.ConnectionResult.accept(
                        MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS,
                        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                    )
            })
            .build()
        session = mediaSession
        notificationManager = PlayerNotificationManager.Builder(
            this,
            PLAYBACK_NOTIF_ID,
            "tv_media_session"
        )
            .setChannelNameResourceId(R.string.tv_media_session_channel)
            .setChannelDescriptionResourceId(R.string.tv_media_session_channel_desc)
            .setMediaDescriptionAdapter(object : PlayerNotificationManager.MediaDescriptionAdapter {
                override fun getCurrentContentTitle(player: Player): CharSequence =
                    player.mediaMetadata.title?.takeIf { it.isNotBlank() } ?: "Tricklenet World TV"

                override fun createCurrentContentIntent(player: Player): PendingIntent? = openPi

                override fun getCurrentContentText(player: Player): CharSequence? =
                    player.mediaMetadata.artist?.takeIf { it.isNotBlank() }

                override fun getCurrentLargeIcon(
                    player: Player,
                    callback: PlayerNotificationManager.BitmapCallback
                ) = null
            })
            .setCustomActionReceiver(object : PlayerNotificationManager.CustomActionReceiver {
                override fun createCustomActions(
                    context: Context,
                    instanceId: Int
                ): Map<String, NotificationCompat.Action> = actions

                override fun getCustomActions(player: Player): List<String> =
                    listOf(ACTION_BACK_15, ACTION_FWD_15, ACTION_STOP)

                override fun onCustomAction(player: Player, action: String, intent: Intent) = Unit
            })
            .build().apply {
                setPlayer(player)
                setSmallIcon(android.R.drawable.ic_media_play)
                setUseNextAction(false)
                setUsePreviousAction(false)
                setUseChronometer(false)
            }
    }

    @UnstableApi
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    @UnstableApi
    override fun onDestroy() {
        isActive = false
        notificationManager?.setPlayer(null)
        notificationManager = null
        session?.release()
        session = null
        try { unregisterReceiver(actionReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    @UnstableApi
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = sharedPlayer
        if (p == null || !p.isPlaying) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val PLAYBACK_NOTIF_ID = 2203
        private const val ACTION_BACK_15 = "com.tricklenet.tv.session.BACK_15"
        private const val ACTION_FWD_15 = "com.tricklenet.tv.session.FWD_15"
        private const val ACTION_STOP = "com.tricklenet.tv.session.STOP"

        @Volatile
        var isActive: Boolean = false
            private set

        /** Single process-wide player, shared between the Activity and the MediaSessionService. */
        @UnstableApi
        fun obtain(context: Context): ExoPlayer {
            sharedPlayer?.let { return it }
            synchronized(this) {
                sharedPlayer?.let { return it }
                val app = context.applicationContext
                val repo = VideoRepository(app)
                val player = ExoPlayer.Builder(app)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(repo.mediaDataSourceFactory()))
                    .build()
                    .apply { setWakeMode(C.WAKE_MODE_NETWORK) }
                sharedPlayer = player
                return player
            }
        }

        @UnstableApi
        fun start(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
