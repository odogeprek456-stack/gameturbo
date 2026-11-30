package com.gamespace.boost

object Shell {
    fun su(cmd: String): String = try {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        out.trim()
    } catch (e: Exception) {
        ""
    }

    fun hasRoot(): Boolean = su("id").contains("uid=0")
}

/** Naikin CPU/GPU min freq (butuh root), simpan nilai asli biar bisa dibalikin. */
object Boost {
    private val originals = LinkedHashMap<String, String>()
    @Volatile var active = false

    fun apply(cpuPct: Int, gpu: Boolean = true) {
        if (active) return
        originals.clear()
        Shell.su("ls -d /sys/devices/system/cpu/cpufreq/policy*")
            .lines().filter { it.isNotBlank() }.forEach { p ->
                val max = Shell.su("cat $p/cpuinfo_max_freq").toLongOrNull() ?: return@forEach
                val f = "$p/scaling_min_freq"
                originals[f] = Shell.su("cat $f")
                Shell.su("echo ${max * cpuPct / 100} > $f")
            }
        if (gpu) {
            val g = "/sys/class/kgsl/kgsl-3d0/devfreq"
            val freqs = Shell.su("cat $g/available_frequencies")
                .split(" ", "\n").mapNotNull { it.trim().toLongOrNull() }.sorted()
            if (freqs.isNotEmpty()) {
                val f = "$g/min_freq"
                originals[f] = Shell.su("cat $f")
                Shell.su("echo ${freqs[freqs.size / 2]} > $f")
            }
        }
        active = true
    }

    fun restore() {
        if (!active) return
        originals.forEach { (f, v) -> if (v.isNotBlank()) Shell.su("echo $v > $f") }
        originals.clear()
        active = false
    }
}
