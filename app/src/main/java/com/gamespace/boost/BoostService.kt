package com.gamespace.boost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.IBinder

class BoostService : Service() {
    @Volatile private var running = false
    private val overlay by lazy { Overlay(applicationContext) }
    private var activeGame = ""
    private var savedFilter = -1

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
        PingMonitor.start(this)
        if (!running) {
            running = true
            Thread { loop() }.start()
        }
        return START_STICKY
    }

    /** Profil per game: 0 Hemat, 1 Seimbang (ikut slider), 2 Performa. */
    private fun profileFor(pkg: String, p: SharedPreferences): Pair<Int, Boolean> =
        when (p.getInt("prof_$pkg", 1)) {
            0 -> 40 to false
            2 -> 80 to true
            else -> p.getInt("cpu", 60) to true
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

            if (inGame) {
                if (State.inGame && activeGame != fg) endSession(p)
                val temp = State.batteryTemp(this)
                if (!State.inGame) startSession(fg, p, temp)
                if (temp > State.maxTemp) State.maxTemp = temp

                // proteksi suhu
                val limit = p.getInt("tempLimit", 43)
                if (!State.throttled && temp >= limit) State.throttled = true
                else if (State.throttled && temp <= limit - 2) State.throttled = false

                if (p.getBoolean("boost", true) && !State.throttled) {
                    val (cpu, gpu) = profileFor(fg, p)
                    Boost.apply(cpu, gpu)
                } else {
                    Boost.restore()
                }
                if (p.getBoolean("overlay", true)) overlay.show() else overlay.hide()
            } else {
                if (State.inGame) endSession(p)
                Boost.restore()
                overlay.hide()
            }
            try { Thread.sleep(3000) } catch (_: InterruptedException) {}
        }
        val p = getSharedPreferences("gs", 0)
        if (State.inGame) endSession(p)
        Boost.restore()
        overlay.hide()
    }

    private fun startSession(game: String, p: SharedPreferences, temp: Double) {
        Boost.restore()
        activeGame = game
        State.inGame = true
        State.currentGame = game
        State.throttled = false
        State.sessionStart = System.currentTimeMillis()
        State.maxTemp = temp
        State.startLevel = State.batteryLevel(this)
        State.routerMs = -1
        State.netMs = -1
        if (p.getBoolean("dnd", false)) setDnd(true)
    }

    private fun endSession(p: SharedPreferences) {
        val dur = (System.currentTimeMillis() - State.sessionStart) / 1000
        val used = State.startLevel - State.batteryLevel(this)
        val name = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(activeGame, 0)).toString()
        } catch (e: Exception) { activeGame }
        if (dur >= 30) {
            val line = "$name|${System.currentTimeMillis()}|$dur|${"%.1f".format(State.maxTemp)}|$used"
            val old = (p.getString("history", "") ?: "").split("\n").filter { it.isNotBlank() }
            p.edit().putString("history", (listOf(line) + old).take(5).joinToString("\n")).apply()
        }
        if (p.getBoolean("dnd", false)) setDnd(false)
        State.inGame = false
        State.currentGame = ""
        State.throttled = false
        activeGame = ""
    }

    private fun setDnd(on: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        if (on) {
            savedFilter = nm.currentInterruptionFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } else if (savedFilter > 0) {
            nm.setInterruptionFilter(savedFilter)
            savedFilter = -1
        }
    }

    override fun onDestroy() {
        running = false
        PingMonitor.stop()
        super.onDestroy()
    }
}
