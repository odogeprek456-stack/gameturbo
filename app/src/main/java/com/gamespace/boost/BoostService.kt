package com.gamespace.boost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.IBinder

class BoostService : Service() {
    @Volatile private var running = false
    private val overlay by lazy { Overlay(applicationContext) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("gs", "Game Space", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "gs")
            .setContentTitle("Game Space aktif")
            .setContentText("Boost otomatis saat game dibuka")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(1, n)
        if (!running) {
            running = true
            Thread { loop() }.start()
        }
        return START_STICKY
    }

    private fun loop() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        var last = System.currentTimeMillis() - 60000
        var fg = ""
        while (running) {
            val now = System.currentTimeMillis()
            try {
                val ev = usm.queryEvents(last, now)
                val e = UsageEvents.Event()
                while (ev.hasNextEvent()) {
                    ev.getNextEvent(e)
                    // 1 = MOVE_TO_FOREGROUND, 7 = ACTIVITY_RESUMED
                    if (e.eventType == 1 || e.eventType == 7) fg = e.packageName
                }
            } catch (_: Exception) {}
            last = now - 500
            val p = getSharedPreferences("gs", 0)
            val games = p.getStringSet("games", emptySet()) ?: emptySet()
            val inGame = fg in games
            if (inGame && p.getBoolean("boost", true)) Boost.apply(p.getInt("cpu", 60)) else Boost.restore()
            if (inGame && p.getBoolean("overlay", true)) overlay.show() else overlay.hide()
            Thread.sleep(3000)
        }
        Boost.restore()
        overlay.hide()
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }
}
