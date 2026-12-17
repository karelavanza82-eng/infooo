package com.hoisly.launcher.lockscreen

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Menjaga lockscreen Hoisly: selama [engaged], layar lain (Recent apps, Home, aplikasi lain) langsung
 * dikembalikan ke lockscreen sampai pengguna menyelesaikan aturannya (swipe atau PIN Hoisly).
 *
 * Dipanggil dari service aksesibilitas (onWindowState) dan dari MainActivity.onResume. Tidak ada delay:
 * kembalinya lockscreen dimulai di event yang sama. Satu percobaan ulang (250 ms) hanya dipakai bila
 * lockscreen belum di depan setelah percobaan pertama.
 *
 * Pengaman supaya HP tidak terkunci selamanya: dilepas saat layar mati, saat fitur dimatikan, saat
 * lockscreen gagal dibuka, dan bila terjadi terlalu banyak pantulan berturut-turut.
 */
object HoislyLockGuard {
    @Volatile var engaged = false
        private set

    /** True saat LockScreenActivity benar-benar di depan (onResume .. onPause). */
    @Volatile var lockOnTop = false

    private val handler = Handler(Looper.getMainLooper())
    private var armedUntil = 0L
    private var allowedPkg: String? = null
    private val bounces = ArrayDeque<Long>()

    /** Paket galeri / pemilih file yang boleh tampil selama pengguna memilih wallpaper. */
    @Volatile var pickerPackages: Set<String> = emptySet()

    /** Notifikasi yang diketuk di lockscreen: dibuka setelah kunci selesai dibuka. */
    @Volatile var pendingNotification: android.app.PendingIntent? = null

    private const val ARM_WINDOW_MS = 3_000L
    private const val MAX_BOUNCES = 12
    private const val BOUNCE_SPAN_MS = 4_000L
    private const val RETRY_MS = 250L

    /** App the user opened from a shortcut after unlocking: never bounced (cleared by [release], e.g. screen off). */
    @Volatile private var userApp: String? = null

    fun openByUser(pkg: String?) {
        release()
        userApp = pkg
    }

    fun engage() {
        engaged = true
        allowedPkg = null
        armedUntil = 0L
        bounces.clear()
    }

    fun release() {
        engaged = false
        lockOnTop = false
        pickerPackages = emptySet()
        userApp = null
        allowedPkg = null
        armedUntil = 0L
        bounces.clear()
        handler.removeCallbacksAndMessages(null)
    }

    /** Dipanggil sebelum membuka kamera aman: jendela berikutnya (kamera) boleh tampil di atas lockscreen. */
    fun allowNextWindow() {
        armedUntil = SystemClock.elapsedRealtime() + ARM_WINDOW_MS
        allowedPkg = null
    }

    private fun looksLikeRecents(pkg: String, cls: String): Boolean {
        val c = cls.lowercase()
        val p = pkg.lowercase()
        if (c.contains("recents") || c.contains("overview") || c.contains("quickstep") || c.contains("taskswitcher")) return true
        // Pada banyak ROM (HiOS/XOS, Pixel) layar Recent apps berada di paket launcher bawaan.
        return p != "com.android.systemui" && p.contains("launcher")
    }

    /**
     * @return true jika jendela ini harus dipantulkan kembali ke lockscreen.
     * @param callActive ada panggilan masuk/aktif: layar telepon tidak boleh ditutup.
     */
    fun shouldBounce(context: Context, pkg: String, cls: String, callActive: Boolean): Boolean {
        if (!engaged) return false
        if (callActive) return false
        if (pkg in pickerPackages || pkg == userApp) return false
        val own = context.packageName
        if (pkg == own) {
            // Jendela overlay Hoisly sendiri (bukan Activity) diabaikan. Lockscreen dan layar bantunya aman; Home tidak.
            if (!cls.endsWith("Activity")) return false
            return !(cls.contains("lockscreen", ignoreCase = true) || cls.contains("PermissionsActivity"))
        }
        if (cls.contains("inputmethod", ignoreCase = true)) return false
        // Rekam layar dari lockscreen: perekam dan dialog izinnya boleh tampil (tidak dipantulkan).
        if (cls.endsWith("ScreenRecordActivity") || cls.contains("GrantPermissions") ||
            cls.contains("MediaProjection") || isScreenRecorder(context, pkg)) return false
        if (pkg == "com.android.systemui") return looksLikeRecents(pkg, cls)
        // Dialog, toast, dan jendela melayang aplikasi lain bukan layar penuh: abaikan. Hanya Activity yang dipantulkan.
        if (!cls.endsWith("Activity")) return false
        val now = SystemClock.elapsedRealtime()
        // Kamera aman yang dibuka dari lockscreen: boleh selama jendelanya di depan.
        if (allowedPkg == pkg) return false
        if (allowedPkg == null && now < armedUntil) { allowedPkg = pkg; return false }
        return true
    }

    private val recorderCache = HashMap<String, Boolean>()
    private val recorderNames = listOf("screenrecord", "screen recorder", "screen record", "perekam layar", "rekam layar")

    /** Dikenali dari nama paket atau nama aplikasi (mis. "Screen Recorder Unlimited"). */
    private fun isScreenRecorder(context: Context, pkg: String): Boolean = recorderCache.getOrPut(pkg) {
        val label = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault("")
        val text = "$pkg $label".lowercase()
        recorderNames.any { it in text }
    }

    /** Kembali ke lockscreen sekarang juga. */
    fun bounce(context: Context) {
        if (!engaged) return
        val now = SystemClock.elapsedRealtime()
        bounces.addLast(now)
        while (bounces.isNotEmpty() && now - bounces.first() > BOUNCE_SPAN_MS) bounces.removeFirst()
        if (bounces.size > MAX_BOUNCES) { release(); return }
        val app = context.applicationContext
        if (!ScreenStateController.relaunch(app)) { release(); return }
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (engaged && !lockOnTop) ScreenStateController.relaunch(app)
        }, RETRY_MS)
    }
}
