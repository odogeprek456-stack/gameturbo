package com.gamespace.boost

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nyalain Game Space otomatis setelah HP restart (kalau Boost otomatis ON). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val p = ctx.getSharedPreferences("gs", 0)
        if (p.getBoolean("auto", false)) {
            ctx.startForegroundService(Intent(ctx, BoostService::class.java))
        }
    }
}
