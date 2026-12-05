package com.hoisly.launcher.controlcenter

/**
 * Read-only report (through Shizuku) of how this phone's font / emoji engine is set up. Nothing is changed.
 * It is the first step towards applying the Hoisly emoji system-wide without zFont: it shows where the
 * phone keeps its emoji font and what zFont leaves behind.
 */
object FontDiagnostic {
    private val SCRIPT = """
echo "== perangkat"
getprop ro.product.brand; getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk; getprop ro.build.display.id
echo "== prop sistem (font/os)"
getprop | grep -iE 'font|emoji|hios|xos|tranos|transsion|os_version' | head -30
echo "== paket terkait"
pm list packages | grep -iE 'theme|font|transsion|hios|xos|zfont|emoji'
echo "== berkas emoji di sistem"
find /system/fonts /product/fonts /system_ext/fonts /data/fonts -iname '*emoji*' -exec ls -l {} \; 2>/dev/null
echo "== dumpsys font"
dumpsys font 2>/dev/null | grep -iE 'emoji|updatable|custom' | head -30
echo "== folder aplikasi tema / zfont"
ls -d /sdcard/Android/data/*theme* /sdcard/Android/data/*font* /sdcard/Android/data/*transsion* 2>/dev/null
ls -la /sdcard/Android/data/com.htetznaing.zfont2 2>/dev/null | head -30
echo "== pengaturan terkait font"
settings list system 2>/dev/null | grep -iE 'font|emoji'
settings list secure 2>/dev/null | grep -iE 'font|emoji'
settings list global 2>/dev/null | grep -iE 'font|emoji'
true
""".trimIndent()

    suspend fun collect(): String {
        val out = Shell.output(SCRIPT) ?: return "Shizuku belum aktif atau izin belum diberikan."
        return out.take(8000)
    }
}
