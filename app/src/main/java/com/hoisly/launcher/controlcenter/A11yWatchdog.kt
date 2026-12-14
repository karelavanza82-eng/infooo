package com.hoisly.launcher.controlcenter

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The part that survives "Clear all".
 *
 * A force-stop kills every process of Hoisly, so nothing inside Hoisly can react. A process started through Shizuku
 * is owned by the adb shell, not by Hoisly, so it keeps running. It is a tiny shell loop that, every 3 seconds,
 * checks whether Hoisly's accessibility service is still in Android's enabled list and, when it is not, writes it back.
 * Android then binds the service again (that also starts Hoisly's process), so the status bar, Control Center,
 * notification pull-down, island and strips come back within about 3 seconds, without anybody pressing Home.
 *
 * Only runs while Shizuku does (it is gone after a reboot; Hoisly starts it again at the next start / boot).
 * The loop stops by itself when Hoisly is uninstalled or when the person switches "Paksa tetap aktif" off.
 */
object A11yWatchdog {
    private const val DIR = "/data/local/tmp"
    private const val SCRIPT = "$DIR/hoisly_keep.sh"
    private const val PID = "$DIR/hoisly_keep.pid"
    private const val OFF = "$DIR/hoisly_keep.off"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun script(pkg: String, service: String): String {
        return """#!/system/bin/sh
echo $$ > $PID
S="$pkg/$service"
N=0
while true; do
  [ -f $OFF ] && rm -f $PID && exit 0
  N=${'$'}((N+1))
  if [ ${'$'}N -ge 20 ]; then
    N=0
    pm path $pkg >/dev/null 2>&1 || { rm -f $PID; exit 0; }
  fi
  CUR=${'$'}(settings get secure enabled_accessibility_services)
  case "${'$'}CUR" in
    *"${'$'}S"*) ;;
    *)
      [ "${'$'}CUR" = "null" ] && CUR=""
      if [ -z "${'$'}CUR" ]; then NEW="${'$'}S"; else NEW="${'$'}CUR:${'$'}S"; fi
      settings put secure enabled_accessibility_services "${'$'}NEW"
      settings put secure accessibility_enabled 1
      ;;
  esac
  sleep 3
done
"""
    }

    /** Starts the loop unless it already runs. Safe to call often; does nothing without Shizuku. */
    fun start(ctx: Context, service: String) {
        val pkg = ctx.packageName
        scope.launch {
            if (!Shell.available()) return@launch
            val body = script(pkg, service)
            // Write the script, then start it detached (setsid) so it is not tied to this call.
            val cmd = "rm -f $OFF; " +
                "if [ -f $PID ] && kill -0 ${'$'}(cat $PID) 2>/dev/null; then exit 0; fi; " +
                "cat > $SCRIPT <<'HOISLY_EOF'\n$body\nHOISLY_EOF\n" +
                "chmod 755 $SCRIPT; " +
                "(setsid sh $SCRIPT >/dev/null 2>&1 </dev/null &) || (nohup sh $SCRIPT >/dev/null 2>&1 </dev/null &)"
            Shell.run(cmd)
        }
    }

    /**
     * Writes the service back RIGHT NOW (and again after 1.5 s and 4 s, because a phone's cleaner may switch it off a moment
     * after "Clear all"). Runs in a Shizuku process, so it still works when Hoisly's own process was killed meanwhile.
     */
    fun restoreNow(ctx: Context, service: String) {
        val pkg = ctx.packageName
        scope.launch {
            if (!Shell.available()) return@launch
            val s = "$pkg/$service"
            val fix = "CUR=${'$'}(settings get secure enabled_accessibility_services); " +
                "case \"${'$'}CUR\" in *$s*) ;; null|'') settings put secure enabled_accessibility_services $s ;; " +
                "*) settings put secure enabled_accessibility_services \"${'$'}CUR:$s\" ;; esac; " +
                "settings put secure accessibility_enabled 1"
            Shell.run("$fix; (sleep 1.5; $fix; sleep 2.5; $fix) >/dev/null 2>&1 &")
        }
    }

    fun stop() {
        scope.launch { Shell.run("touch $OFF; [ -f $PID ] && kill ${'$'}(cat $PID) 2>/dev/null; rm -f $PID") }
    }

    /**
     * Without WRITE_SECURE_SETTINGS: Shizuku writes the list once and grants the permission to Hoisly for good,
     * so from then on Hoisly can restore the service itself without Shizuku.
     */
    fun restoreWithShizuku(ctx: Context, service: String) {
        val pkg = ctx.packageName
        scope.launch {
            if (!Shell.available()) return@launch
            Shell.run("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
        }
    }
}
