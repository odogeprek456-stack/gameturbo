package com.gamespace.boost

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.AppOpsManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private val prefs by lazy { getSharedPreferences("gs", 0) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun games(): MutableSet<String> =
        (prefs.getStringSet("games", emptySet()) ?: emptySet()).toMutableSet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        val sv = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(28), dp(16), dp(24))
        }
        sv.addView(root)
        setContentView(sv)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) render()
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val m = ops.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    private fun text(s: String, size: Float = 14f) = TextView(this).apply {
        text = s
        textSize = size
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun btn(s: String, onClick: () -> Unit) = Button(this).apply {
        text = s
        setOnClickListener { onClick() }
    }

    private fun render() {
        root.removeAllViews()
        root.addView(text("Game Space", 26f))

        val rootOk = Shell.hasRoot()
        root.addView(text(if (rootOk) "Root: aktif (boost CPU/GPU tersedia)" else "Root: tidak ada (boost CPU/GPU nonaktif, fitur lain tetap jalan)"))
        root.addView(text(if (hasUsageAccess()) "Usage Access: diizinkan" else "Usage Access: belum diizinkan"))
        if (!hasUsageAccess()) {
            root.addView(btn("Beri izin Usage Access") {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            })
        }

        val auto = prefs.getBoolean("auto", false)
        root.addView(btn(if (auto) "Boost otomatis: ON (tap untuk matikan)" else "Boost otomatis: OFF (tap untuk nyalakan)") {
            val on = !prefs.getBoolean("auto", false)
            prefs.edit().putBoolean("auto", on).apply()
            val i = Intent(this, BoostService::class.java)
            if (on) startForegroundService(i) else stopService(i)
            render()
        })

        val ov = prefs.getBoolean("overlay", true)
        root.addView(btn(if (ov) "Pop up overlay: ON (tap untuk matikan)" else "Pop up overlay: OFF (tap untuk nyalakan)") {
            prefs.edit().putBoolean("overlay", !ov).apply()
            render()
        })
        if (!Settings.canDrawOverlays(this)) {
            root.addView(btn("Beri izin tampil di atas app lain") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            })
        }

        val pct = prefs.getInt("cpu", 60)
        val lbl = text("CPU minimum: $pct% dari max")
        root.addView(lbl)
        root.addView(SeekBar(this).apply {
            max = 30
            progress = pct - 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lbl.text = "CPU minimum: ${p + 50}% dari max"
                    prefs.edit().putInt("cpu", p + 50).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        root.addView(btn("Bersihkan RAM") { cleanRam() })

        root.addView(text("Game saya", 20f))
        val g = games()
        if (g.isEmpty()) root.addView(text("Belum ada game. Tap \"Tambah game\"."))
        g.forEach { pkg ->
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) { pkg }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = label
                textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(btn("Main") {
                val li = packageManager.getLaunchIntentForPackage(pkg)
                if (li != null) startActivity(li) else Toast.makeText(this, "Tidak bisa dibuka", Toast.LENGTH_SHORT).show()
            })
            row.addView(btn("Hapus") {
                val s = games(); s.remove(pkg)
                prefs.edit().putStringSet("games", s).apply()
                render()
            })
            root.addView(row)
        }
        root.addView(btn("Tambah game") { addGames() })
    }

    private fun launcherApps(): List<Pair<String, String>> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    private fun addGames() {
        val apps = launcherApps()
        val cur = games()
        val checked = BooleanArray(apps.size) { apps[it].first in cur }
        AlertDialog.Builder(this)
            .setTitle("Pilih game")
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("Simpan") { _, _ ->
                val s = mutableSetOf<String>()
                apps.forEachIndexed { i, a -> if (checked[i]) s.add(a.first) }
                prefs.edit().putStringSet("games", s).apply()
                render()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun cleanRam() {
        val am = getSystemService(ActivityManager::class.java)
        val keep = games()
        var n = 0
        launcherApps().forEach { (pkg, _) ->
            if (pkg !in keep) {
                am.killBackgroundProcesses(pkg)
                n++
            }
        }
        Toast.makeText(this, "Proses background dibersihkan ($n app)", Toast.LENGTH_SHORT).show()
    }
}
