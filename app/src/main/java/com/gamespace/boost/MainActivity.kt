package com.gamespace.boost

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.AppOpsManager
import android.content.res.ColorStateList
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var rootOk: Boolean? = null
    private val prefs by lazy { getSharedPreferences("gs", 0) }

    private fun dp(v: Int) = Ui.dp(this, v)
    private fun games(): MutableSet<String> =
        (prefs.getStringSet("games", emptySet()) ?: emptySet()).toMutableSet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        val sv = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(28), dp(16), dp(28))
        }
        sv.addView(root)
        setContentView(sv)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (!::root.isInitialized) return
        render()
        Thread {
            val r = Shell.hasRoot()
            runOnUiThread { rootOk = r; render() }
        }.start()
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val m = ops.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    private fun statusRow(card: LinearLayout, title: String, ok: Boolean?, detail: String,
                          actionLabel: String? = null, action: (() -> Unit)? = null) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val dotColor = when (ok) { true -> Ui.OK; false -> Ui.WARN; null -> Ui.MUTED }
        row.addView(Ui.label(this, "●", 14f, dotColor).apply { setPadding(0, 0, dp(10), 0) })
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(Ui.label(this, title, 14f, Ui.TEXT, true))
        col.addView(Ui.label(this, detail, 12f, Ui.MUTED))
        row.addView(col)
        if (ok == false && actionLabel != null && action != null) {
            row.addView(Ui.ghostBtn(this, actionLabel, 12f, 6) { action() })
        }
        card.addView(row)
    }

    private fun switchRow(card: LinearLayout, title: String, sub: String, checked: Boolean,
                          onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(Ui.label(this, title, 15f, Ui.TEXT, true))
        col.addView(Ui.label(this, sub, 12f, Ui.MUTED))
        row.addView(col)
        val sw = Switch(this)
        Ui.tintSwitch(sw)
        sw.isChecked = checked
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }
        row.addView(sw)
        card.addView(row)
    }

    private fun render() {
        root.removeAllViews()

        // Header
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.label(this, "Game Space", 28f, Ui.TEXT, true))
        head.addView(Ui.label(this, "BETA", 10f, Ui.BG, true).apply {
            background = Ui.gradient(this@MainActivity, 8)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(10) }
        })
        root.addView(head)
        root.addView(Ui.label(this, "Booster performa buat game kesayangan lu", 13f, Ui.MUTED).apply {
            layoutParams = Ui.params(this@MainActivity, 16)
        })

        // Status
        val st = Ui.card(this)
        st.addView(Ui.label(this, "STATUS", 11f, Ui.ACCENT, true))
        val r = rootOk
        statusRow(st, "Root", r,
            when (r) { true -> "Aktif, boost CPU/GPU tersedia"; false -> "Tidak ada, boost CPU/GPU nonaktif"; null -> "Memeriksa..." })
        val usage = hasUsageAccess()
        statusRow(st, "Usage Access", usage,
            if (usage) "Diizinkan" else "Dibutuhkan buat deteksi game aktif",
            "Izinkan") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        val ovPerm = Settings.canDrawOverlays(this)
        statusRow(st, "Tampil di atas app lain", ovPerm,
            if (ovPerm) "Diizinkan" else "Dibutuhkan buat pop up",
            "Izinkan") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        root.addView(st)

        // Kontrol
        val ct = Ui.card(this)
        ct.addView(Ui.label(this, "KONTROL", 11f, Ui.ACCENT, true))
        switchRow(ct, "Boost otomatis", "Naikin CPU/GPU saat game dibuka", prefs.getBoolean("auto", false)) { on ->
            prefs.edit().putBoolean("auto", on).apply()
            val i = Intent(this, BoostService::class.java)
            if (on) startForegroundService(i) else stopService(i)
        }
        switchRow(ct, "Pop up overlay", "Bubble GS melayang di atas game", prefs.getBoolean("overlay", true)) { on ->
            prefs.edit().putBoolean("overlay", on).apply()
        }
        val pct = prefs.getInt("cpu", 60)
        val lbl = Ui.label(this, "CPU minimum: $pct% dari max", 13f, Ui.TEXT).apply {
            setPadding(0, dp(10), 0, 0)
        }
        ct.addView(lbl)
        ct.addView(SeekBar(this).apply {
            max = 30
            progress = pct - 50
            progressTintList = ColorStateList.valueOf(Ui.ACCENT)
            thumbTintList = ColorStateList.valueOf(Ui.ACCENT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lbl.text = "CPU minimum: ${p + 50}% dari max"
                    prefs.edit().putInt("cpu", p + 50).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        root.addView(ct)

        root.addView(Ui.gradBtn(this, "Bersihkan RAM", 15f, 14) { cleanRam() }.apply {
            layoutParams = Ui.params(this@MainActivity, 18)
        })

        // Game
        val gh = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = Ui.params(this@MainActivity, 8)
        }
        gh.addView(Ui.label(this, "Game saya", 18f, Ui.TEXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        gh.addView(Ui.ghostBtn(this, "+ Tambah") { addGames() })
        root.addView(gh)

        val g = games()
        if (g.isEmpty()) {
            val empty = Ui.card(this)
            empty.addView(Ui.label(this, "Belum ada game. Tap \"+ Tambah\" buat pilih game.", 13f, Ui.MUTED))
            root.addView(empty)
        }
        g.forEach { pkg ->
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) { pkg }
            val icon = try { packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }
            val gc = Ui.card(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (icon != null) {
                gc.addView(ImageView(this).apply {
                    setImageDrawable(icon)
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                })
            }
            gc.addView(Ui.label(this, label, 15f, Ui.TEXT, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            gc.addView(Ui.gradBtn(this, "Main", 13f, 8) {
                val li = packageManager.getLaunchIntentForPackage(pkg)
                if (li != null) startActivity(li) else Toast.makeText(this, "Tidak bisa dibuka", Toast.LENGTH_SHORT).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
            })
            gc.addView(Ui.ghostBtn(this, "✕") {
                val s = games(); s.remove(pkg)
                prefs.edit().putStringSet("games", s).apply()
                render()
            })
            root.addView(gc)
        }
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
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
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
