package com.gamespace.boost

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var frame: FrameLayout
    private lateinit var bg: GameBackground
    private lateinit var root: LinearLayout
    private var splash: SplashView? = null
    private var rootOk: Boolean? = null
    private val prefs by lazy { getSharedPreferences("gs", 0) }
    private val profNames = arrayOf("Hemat", "Seimbang", "Performa")

    private fun dp(v: Int) = Ui.dp(this, v)
    private fun games(): MutableSet<String> =
        (prefs.getStringSet("games", emptySet()) ?: emptySet()).toMutableSet()

    private fun profColor(i: Int) = when (i) { 0 -> Ui.OK; 2 -> Ui.WARN; else -> Ui.ACCENT }

    private fun appLabel(pkg: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        frame = FrameLayout(this)
        bg = GameBackground(this)
        frame.addView(bg, FrameLayout.LayoutParams(match, match))
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        val sv = ScrollView(this)
        sv.addView(root)
        frame.addView(sv, FrameLayout.LayoutParams(match, match))
        val sp = SplashView(this) { finishSplash() }
        splash = sp
        frame.addView(sp, FrameLayout.LayoutParams(match, match))
        setContentView(frame)
        loadWallpaper()
        render()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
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

    // ---------- Splash & animasi masuk ----------
    private fun finishSplash() {
        val s = splash ?: return
        splash = null
        s.animate().alpha(0f).setDuration(450).withEndAction { frame.removeView(s) }.start()
        animateIn(root, 0)
    }

    private fun animateIn(vg: ViewGroup, startDelay: Long): Long {
        var d = startDelay
        for (i in 0 until vg.childCount) {
            val v = vg.getChildAt(i)
            if (v.tag == "col" && v is ViewGroup) {
                d = animateIn(v, d)
                continue
            }
            v.alpha = 0f
            v.translationY = dp(28).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(d).setDuration(420)
                .setInterpolator(DecelerateInterpolator()).start()
            d += 70
        }
        return d
    }

    // ---------- Wallpaper ----------
    private fun loadWallpaper() {
        val s = prefs.getString("wall", null)
        if (s == null) { bg.bitmap = null; return }
        Thread {
            val bmp = try {
                val uri = Uri.parse(s)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var sample = 1
                while (o.outWidth / sample > 1600 || o.outHeight / sample > 1600) sample *= 2
                val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
            } catch (e: Exception) { null }
            runOnUiThread { bg.bitmap = bmp }
        }.start()
    }

    private fun pickWallpaper() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(i, 77)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77 && resultCode == RESULT_OK) {
            val u = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            prefs.edit().putString("wall", u.toString()).apply()
            loadWallpaper()
        }
    }

    // ---------- Helper UI ----------
    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val m = ops.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    private fun section(card: LinearLayout, t: String) {
        card.addView(Ui.label(this, t, 11f, Ui.ACCENT, true, 0.15f))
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

    private fun slider(card: LinearLayout, labelOf: (Int) -> String, minV: Int, maxV: Int,
                       key: String, def: Int) {
        val cur = prefs.getInt(key, def)
        val lbl = Ui.label(this, labelOf(cur), 13f, Ui.TEXT).apply { setPadding(0, dp(10), 0, 0) }
        card.addView(lbl)
        card.addView(SeekBar(this).apply {
            this.max = maxV - minV
            progress = cur - minV
            progressTintList = ColorStateList.valueOf(Ui.ACCENT)
            thumbTintList = ColorStateList.valueOf(Ui.ACCENT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lbl.text = labelOf(p + minV)
                    prefs.edit().putInt(key, p + minV).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
    }

    private fun dur(s: Long) =
        if (s >= 3600) "${s / 3600}j ${(s % 3600) / 60}m" else "${s / 60}m ${s % 60}d"

    // ---------- Render ----------
    private fun render() {
        root.removeAllViews()
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        // Header
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.neon(Ui.label(this, "GAME SPACE", 28f, Ui.TEXT, true, 0.08f)))
        val beta = Ui.label(this, "BETA", 10f, Ui.BG, true).apply {
            background = Ui.gradient(this@MainActivity, 8)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(10) }
        }
        Ui.pulse(beta, 1f, 0.55f, 1200)
        head.addView(beta)
        root.addView(head)
        root.addView(Ui.label(this, "Level up performa game kesayangan lu", 13f, Ui.MUTED).apply {
            layoutParams = Ui.params(this@MainActivity, 16)
        })

        // Kolom (landscape = 2 kolom)
        val a: LinearLayout
        val b: LinearLayout
        if (landscape) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; tag = "col" }
            a = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; tag = "col"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginEnd = dp(6) }
            }
            b = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; tag = "col"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginStart = dp(6) }
            }
            row.addView(a); row.addView(b)
            root.addView(row)
        } else {
            a = root; b = root
        }

        // Hero status
        val hero = Ui.card(this)
        val hrow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val active = State.inGame
        val auto = prefs.getBoolean("auto", false)
        val dot = Ui.label(this, "●", 18f, if (active) Ui.OK else if (auto) Ui.ACCENT else Ui.MUTED)
            .apply { setPadding(0, 0, dp(12), 0) }
        if (active || auto) Ui.pulse(dot)
        hrow.addView(dot)
        val hcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = if (active) "GAME MODE AKTIF" else if (auto) "STANDBY" else "MATI"
        hcol.addView(Ui.neon(Ui.label(this, title, 16f, Ui.TEXT, true, 0.1f),
            if (active) Ui.OK else Ui.ACCENT))
        hcol.addView(Ui.label(this,
            if (active) appLabel(State.currentGame) else if (auto) "Menunggu game dibuka" else "Nyalakan Boost otomatis buat mulai",
            12f, Ui.MUTED))
        hrow.addView(hcol)
        hero.addView(hrow)
        a.addView(hero)

        // Status
        val st = Ui.card(this)
        section(st, "STATUS")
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
        val nm = getSystemService(NotificationManager::class.java)
        val dndPerm = nm.isNotificationPolicyAccessGranted
        statusRow(st, "Akses Jangan Ganggu", dndPerm,
            if (dndPerm) "Diizinkan" else "Dibutuhkan buat mode Jangan Ganggu",
            "Izinkan") { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        a.addView(st)

        // Kontrol
        val ct = Ui.card(this)
        section(ct, "KONTROL")
        switchRow(ct, "Boost otomatis", "Aktif juga setelah HP restart", auto) { on ->
            prefs.edit().putBoolean("auto", on).apply()
            val i = Intent(this, BoostService::class.java)
            if (on) startForegroundService(i) else stopService(i)
        }
        switchRow(ct, "Pop up overlay", "Bubble GS melayang di atas game", prefs.getBoolean("overlay", true)) { on ->
            prefs.edit().putBoolean("overlay", on).apply()
        }
        switchRow(ct, "Jangan Ganggu", "Blokir notifikasi saat main", prefs.getBoolean("dnd", false)) { on ->
            prefs.edit().putBoolean("dnd", on).apply()
            if (on && !nm.isNotificationPolicyAccessGranted) {
                Toast.makeText(this, "Izinkan akses Jangan Ganggu dulu", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
        slider(ct, { "CPU minimum (profil Seimbang): $it% dari max" }, 50, 80, "cpu", 60)
        slider(ct, { "Proteksi suhu: boost turun di $it°C" }, 38, 48, "tempLimit", 43)
        a.addView(ct)

        // Wallpaper
        val wc = Ui.card(this)
        section(wc, "WALLPAPER")
        val wrow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        wrow.addView(Ui.gradBtn(this, "Ganti wallpaper", 13f, 9) { pickWallpaper() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(8) }
        })
        wrow.addView(Ui.ghostBtn(this, "Reset", 13f, 9) {
            prefs.edit().remove("wall").apply()
            loadWallpaper()
        })
        wc.addView(wrow)
        b.addView(wc)

        b.addView(Ui.gradBtn(this, "Bersihkan RAM", 15f, 14) { cleanRam() }.apply {
            layoutParams = Ui.params(this@MainActivity, 16)
        })

        // Game saya
        val gh = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = Ui.params(this@MainActivity, 8)
        }
        gh.addView(Ui.neon(Ui.label(this, "Game saya", 18f, Ui.TEXT, true)).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        gh.addView(Ui.ghostBtn(this, "+ Tambah") { addGames() })
        b.addView(gh)

        val g = games()
        if (g.isEmpty()) {
            val empty = Ui.card(this)
            empty.addView(Ui.label(this, "Belum ada game. Tap \"+ Tambah\" buat pilih game.", 13f, Ui.MUTED))
            b.addView(empty)
        } else {
            b.addView(Ui.label(this,
                "Profil: Hemat (CPU 40%, GPU normal) | Seimbang (ikut slider) | Performa (CPU 80%, GPU naik)",
                11f, Ui.MUTED).apply { layoutParams = Ui.params(this@MainActivity, 8) })
        }
        g.forEach { pkg ->
            val icon = try { packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }
            val gc = Ui.card(this)
            val r1 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (icon != null) {
                r1.addView(ImageView(this).apply {
                    setImageDrawable(icon)
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                })
            }
            r1.addView(Ui.label(this, appLabel(pkg), 15f, Ui.TEXT, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            r1.addView(Ui.gradBtn(this, "Main", 13f, 8) {
                val li = packageManager.getLaunchIntentForPackage(pkg)
                if (li != null) startActivity(li) else Toast.makeText(this, "Tidak bisa dibuka", Toast.LENGTH_SHORT).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
            })
            r1.addView(Ui.ghostBtn(this, "✕") {
                val s = games(); s.remove(pkg)
                prefs.edit().putStringSet("games", s).apply()
                render()
            })
            gc.addView(r1)
            val prof = prefs.getInt("prof_$pkg", 1).coerceIn(0, 2)
            val chip = Ui.ghostBtn(this, "Profil: ${profNames[prof]}  ▸", 12f, 6) {
                val n = (prefs.getInt("prof_$pkg", 1) + 1) % 3
                prefs.edit().putInt("prof_$pkg", n).apply()
                render()
            }
            chip.setTextColor(profColor(prof))
            chip.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            gc.addView(chip)
            b.addView(gc)
        }

        // Statistik sesi
        val sc = Ui.card(this)
        section(sc, "STATISTIK SESI")
        val hist = (prefs.getString("history", "") ?: "").split("\n").filter { it.isNotBlank() }
        if (hist.isEmpty()) {
            sc.addView(Ui.label(this, "Belum ada sesi (dicatat kalau main minimal 30 detik).", 12f, Ui.MUTED)
                .apply { setPadding(0, dp(6), 0, 0) })
        }
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale("id"))
        hist.forEach { line ->
            val f = line.split("|")
            if (f.size >= 5) {
                val used = f[4].toIntOrNull() ?: 0
                val batt = if (used > 0) "-$used%" else "±0%"
                val ts = f[1].toLongOrNull() ?: 0L
                sc.addView(Ui.label(this, f[0], 14f, Ui.TEXT, true).apply { setPadding(0, dp(8), 0, 0) })
                sc.addView(Ui.label(this,
                    "${fmt.format(Date(ts))}  •  ${dur(f[2].toLongOrNull() ?: 0L)}  •  suhu maks ${f[3]}°C  •  baterai $batt",
                    12f, Ui.MUTED))
            }
        }
        if (hist.isNotEmpty()) {
            sc.addView(Ui.ghostBtn(this, "Hapus riwayat", 12f, 6) {
                prefs.edit().remove("history").apply()
                render()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            })
        }
        b.addView(sc)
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
