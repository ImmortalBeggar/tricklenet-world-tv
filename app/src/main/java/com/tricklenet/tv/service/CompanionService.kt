package com.tricklenet.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tricklenet.tv.companion.CompanionTiers
import com.tricklenet.tv.companion.CompanionTranscoder
import com.tricklenet.tv.companion.CompanionWire
import com.tricklenet.tv.data.TvLog
import com.tricklenet.tv.ui.HomeActivity
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Companion server: runs on the high-bandwidth friend's phone.
 * Listens on TCP 8765; each client connection asks for a video + tier and gets a tiny
 * re-encoded MPEG-TS stream (H.264 + AAC). The slow phone never fetches normal video.
 *
 * Foreground service (mediaPlayback) so it keeps running with the screen off.
 */
class CompanionService : Service() {
    private val running = AtomicBoolean(false)
    private val clients = AtomicInteger(0)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var lock: WifiManager.WifiLock? = null

    companion object {
        const val ACTION_START = "com.tricklenet.tv.companion.START"
        const val ACTION_STOP = "com.tricklenet.tv.companion.STOP"
        const val EXTRA_SECRET = "secret"
        const val NOTIF_CHANNEL = "companion_server"
        const val NOTIF_ID = 2301
        /** Reject excess connections instead of spawning unbounded client threads. */
        private const val MAX_CLIENTS = 6
        val runningState = AtomicBoolean(false)
        val clientCount = AtomicInteger(0)
        val lastEvent = AtomicReference("Companion server stopped")

        fun lanAddressesStatic(): List<String> {
            val out = mutableListOf<String>()
            try {
                val ifs = NetworkInterface.getNetworkInterfaces() ?: return out
                for (ni in ifs) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (addr: InetAddress in ni.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr.address.size == 4) {
                            out.add(addr.hostAddress ?: continue)
                        }
                    }
                }
            } catch (_: Exception) {}
            return out.distinct()
        }

        fun lastEventText(): String = lastEvent.get()
        fun isRunning(): Boolean = runningState.get()
        fun clients(): Int = clientCount.get()

        fun start(context: Context, secret: String) {
            context.getSharedPreferences(CompanionWire.PREFS, Context.MODE_PRIVATE)
                .edit().putString(CompanionWire.SERVER_SECRET_KEY, secret).apply()
            val i = Intent(context, CompanionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECRET, secret)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i)
            else context.startService(i)
        }

        fun stop(context: Context) {
            val i = Intent(context, CompanionService::class.java).apply { action = ACTION_STOP }
            context.stopService(i)
        }

        fun storedSecret(context: Context): String =
            context.getSharedPreferences(CompanionWire.PREFS, Context.MODE_PRIVATE)
                .getString(CompanionWire.SERVER_SECRET_KEY, "").orEmpty()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServer()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val secret = intent?.getStringExtra(EXTRA_SECRET).orEmpty().ifBlank {
                    getSharedPreferences(CompanionWire.PREFS, MODE_PRIVATE)
                        .getString(CompanionWire.SERVER_SECRET_KEY, "").orEmpty()
                }
                if (secret.isBlank()) {
                    lastEvent.set("No companion secret set")
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (secret.length < 4) {
                    lastEvent.set("Companion secret too short")
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!running.compareAndSet(false, true)) {
                    return START_STICKY
                }
                runningState.set(true)
                startInForeground(secret)
                startServer(secret)
            }
        }
        return START_STICKY
    }

    private fun startInForeground(secret: String) {
        val open = openIntent()
        val notif: Notification = NotificationCompat.Builder(this, NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("📡 Tricklenet Companion server")
            .setContentText("Listening on port ${CompanionWire.PORT} • code hidden (open Companion tab)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 30,
        Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun updateNotification(extra: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(this, NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("📡 Tricklenet Companion server")
            .setContentText(extra.take(110))
            .setStyle(NotificationCompat.BigTextStyle().bigText(extra.take(240)))
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(openIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try { nm.notify(NOTIF_ID, notif) } catch (_: Exception) {}
    }

    private fun startServer(secret: String) {
        try {
            val wifi = getSystemService(WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL
            }
            lock = wifi?.createWifiLock(mode, "TricklenetCompanion")?.also { runCatching { it.acquire() } }
        } catch (_: Exception) {}

        val ss = try {
            // Explicit IPv4 wildcard: reachable over LAN / hotspot / Tailscale, bounded backlog.
            ServerSocket(CompanionWire.PORT, 8, InetAddress.getByName("0.0.0.0")).apply { reuseAddress = true }
        } catch (e: Exception) {
            running.set(false)
            runningState.set(false)
            lastEvent.set("Could not open port ${CompanionWire.PORT}: ${e.message?.take(80)}")
            TvLog.add("COMPANION", "bind failed: ${e.message?.take(120)}")
            updateNotification(lastEvent.get())
            stopSelf()
            return
        }
        serverSocket = ss
        val where = lanAddressesStatic().firstOrNull() ?: "this phone"
        lastEvent.set("Listening on $where:${CompanionWire.PORT}")
        updateNotification(lastEvent.get())
        TvLog.add("COMPANION", "server listening on ${CompanionWire.PORT} ($where)")

        acceptThread = Thread({
            while (running.get()) {
                try {
                    val s = ss.accept()
                    Thread({ handleClient(s, secret) }, "companion-client").apply {
                        isDaemon = true
                        start()
                    }
                } catch (e: Exception) {
                    if (!running.get()) break
                    TvLog.add("COMPANION", "accept error: ${e.message?.take(80)}")
                }
            }
        }, "companion-accept").apply { isDaemon = true; start() }
    }

    private fun handleClient(socket: Socket, secret: String) {
        val active = clients.incrementAndGet()
        if (active > MAX_CLIENTS) {
            val left = clients.decrementAndGet()
            clientCount.set(left)
            runCatching {
                socket.soTimeout = 2000
                socket.getOutputStream().write("ERR|server busy (max $MAX_CLIENTS clients)\n".toByteArray())
                socket.getOutputStream().flush()
            }
            runCatching { socket.close() }
            return
        }
        clientCount.set(active)
        var streaming = false
        try {
            socket.soTimeout = 20000
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream(), 4096)
            val out = socket.getOutputStream()
            val line = CompanionWire.readLine(input)
            if (line == null) { socket.close(); return }
            val from = socket.inetAddress?.hostAddress ?: "?"
            TvLog.add("COMPANION", "request from $from")
            val parts = line.split('|')
            if (parts.size < 4 || parts[0] != CompanionWire.MAGIC) {
                out.write("ERR|bad request\n".toByteArray()); out.flush(); socket.close(); return
            }
            val gotSecret = parts[1].trim()
            val tier = CompanionTiers.byId(parts[2])
            val videoId = parts[3].trim()
            // Constant-time comparison so response timing does not leak the secret prefix.
            val secretOk = java.security.MessageDigest.isEqual(
                gotSecret.toByteArray(Charsets.UTF_8), secret.toByteArray(Charsets.UTF_8)
            )
            if (!secretOk) {
                TvLog.add("COMPANION", "rejected: wrong secret from $from")
                out.write("ERR|wrong companion secret\n".toByteArray()); out.flush(); socket.close(); return
            }
            if (!videoId.matches(Regex("^[A-Za-z0-9_-]{6,20}$"))) {
                out.write("ERR|bad video id\n".toByteArray()); out.flush(); socket.close(); return
            }
            lastEvent.set("Streaming $videoId at ${tier.label} ($active client${if (active == 1) "" else "s"})")
            updateNotification(lastEvent.get())
            TvLog.add("COMPANION", "stream $videoId tier=${tier.id} to $from")
            val stop = { !running.get() || socket.isClosed || socket.isOutputShutdown }
            CompanionTranscoder.stream(out, tier, videoId, stop) { streaming = true }
            TvLog.add("COMPANION", "stream $videoId finished")
        } catch (e: Exception) {
            TvLog.add("COMPANION", "client error ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            // Only frame an ERR line before the OK handshake; afterwards bytes are raw MPEG-TS.
            if (!streaming) try {
                val os = socket.getOutputStream()
                os.write("ERR|${CompanionWire.sanitize(e.message ?: "stream failed")}\n".toByteArray())
                os.flush()
            } catch (_: Exception) {}
        } finally {
            try { socket.close() } catch (_: Exception) {}
            val left = clients.decrementAndGet()
            clientCount.set(left)
            if (running.get() && left <= 0) {
                val where = lanAddressesStatic().firstOrNull() ?: "this phone"
                lastEvent.set("Listening on $where:${CompanionWire.PORT} • idle")
                updateNotification(lastEvent.get())
            }
        }
    }

    private fun stopServer() {
        running.set(false)
        runningState.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        try { acceptThread?.interrupt() } catch (_: Exception) {}
        acceptThread = null
        try { lock?.release() } catch (_: Exception) {}
        lock = null
        lastEvent.set("Companion server stopped")
        TvLog.add("COMPANION", "server stopped")
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(
                NotificationChannel(NOTIF_CHANNEL, "Companion server", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tricklenet Companion server status"
                    setShowBadge(false)
                }
            )
        }
    }
}
