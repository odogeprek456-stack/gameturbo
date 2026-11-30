package com.gamespace.boost

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager

/** Status bersama (satu proses) antara service, overlay, dan UI. */
object State {
    @Volatile var inGame = false
    @Volatile var currentGame = ""
    @Volatile var throttled = false
    @Volatile var routerMs = -1
    @Volatile var netMs = -1
    @Volatile var sessionStart = 0L
    @Volatile var maxTemp = 0.0
    @Volatile var startLevel = -1

    fun batteryTemp(ctx: Context): Double {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    }

    fun batteryLevel(ctx: Context): Int {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    }
}

/** Ping ke router (gateway) dan internet (8.8.8.8) selama game aktif. */
object PingMonitor {
    @Volatile private var running = false

    fun start(ctx: Context) {
        if (running) return
        running = true
        val app = ctx.applicationContext
        Thread { loop(app) }.start()
    }

    fun stop() { running = false }

    private fun loop(ctx: Context) {
        while (running) {
            if (State.inGame) {
                State.routerMs = ping(gateway(ctx))
                State.netMs = ping("8.8.8.8")
            }
            try { Thread.sleep(3000) } catch (_: InterruptedException) {}
        }
    }

    private fun gateway(ctx: Context): String {
        val pref = ctx.getSharedPreferences("gs", 0).getString("gateway", "") ?: ""
        if (pref.isNotBlank()) return pref
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val lp = cm.getLinkProperties(cm.activeNetwork)
            lp?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }
                ?.gateway?.hostAddress ?: "192.168.1.1"
        } catch (e: Exception) {
            "192.168.1.1"
        }
    }

    private fun ping(host: String): Int = try {
        val p = Runtime.getRuntime().exec(arrayOf("ping", "-c", "1", "-W", "1", host))
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        Regex("time=([0-9.]+)").find(out)?.groupValues?.get(1)?.toDouble()?.toInt() ?: -1
    } catch (e: Exception) {
        -1
    }
}
