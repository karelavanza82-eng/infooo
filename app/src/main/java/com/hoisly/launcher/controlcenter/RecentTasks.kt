package com.hoisly.launcher.controlcenter

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.hardware.HardwareBuffer
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/** One card of the iOS-style app switcher. */
data class RecentTask(
    val taskId: Int,
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val snapshot: ImageBitmap?,
)

/**
 * Recent tasks and their thumbnails.
 *
 * Android only hands task lists and snapshots to system apps, so this talks to the system's
 * ActivityTaskManager through Shizuku (the same single grant the status bar and lock screen already use).
 * Every call is reflection against a hidden API; any failure returns null / false and the caller falls
 * back to the phone's own Recents screen.
 */
object RecentTasks {
    private const val TAG = "OpRecents"
    private const val MAX_TASKS = 12
    private const val FULL_SNAPSHOTS = 6
    private const val RECENT_IGNORE_UNAVAILABLE = 2

    private var service: Any? = null
    private var atmClass: Class<*>? = null
    private var bypassed = false

    @Synchronized
    private fun binder(): Any? {
        service?.let { return it }
        return try {
            if (!bypassed) {
                HiddenApiBypass.addHiddenApiExemptions("L")
                bypassed = true
            }
            val raw: IBinder = SystemServiceHelper.getSystemService("activity_task") ?: return null
            val wrapped = ShizukuBinderWrapper(raw)
            val cls = Class.forName("android.app.IActivityTaskManager")
            val stub = Class.forName("android.app.IActivityTaskManager\$Stub")
            val obj = stub.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
            atmClass = cls
            service = obj
            obj
        } catch (t: Throwable) {
            Log.w(TAG, "ActivityTaskManager unavailable", t)
            null
        }
    }

    @Synchronized
    private fun reset() {
        service = null
    }

    private fun Any.field(name: String): Any? = try {
        javaClass.getField(name).get(this)
    } catch (_: Throwable) {
        null
    }

    /** Recent tasks, newest first, with icon, label and snapshot; null when Shizuku or the hidden API is not usable. */
    suspend fun load(context: Context): List<RecentTask>? = withContext(Dispatchers.IO) {
        if (!Shell.available()) return@withContext null
        try {
            val svc = binder() ?: return@withContext null
            val cls = atmClass ?: return@withContext null
            val intType = Int::class.javaPrimitiveType
            val get = cls.getMethod("getRecentTasks", intType, intType, intType)
            val slice = get.invoke(svc, MAX_TASKS * 2, RECENT_IGNORE_UNAVAILABLE, android.os.Process.myUid() / 100000)
                ?: return@withContext null
            val raw = slice.javaClass.getMethod("getList").invoke(slice) as? List<*> ?: return@withContext null
            val pm = context.packageManager
            val out = ArrayList<RecentTask>()
            for (info in raw) {
                if (info == null || out.size >= MAX_TASKS) continue
                val taskId = (info.field("taskId") as? Int) ?: continue
                if (taskId < 0) continue
                val base = info.field("baseIntent") as? Intent
                if (base?.categories?.contains(Intent.CATEGORY_HOME) == true) continue
                val component = base?.component ?: (info.field("topActivity") as? ComponentName)
                val pkg = component?.packageName ?: base?.`package` ?: continue
                if (pkg == "com.android.systemui") continue
                val appInfo = try { pm.getApplicationInfo(pkg, 0) } catch (_: Throwable) { null }
                val label = try { appInfo?.loadLabel(pm)?.toString() } catch (_: Throwable) { null } ?: pkg
                val icon = try {
                    appInfo?.let { pm.getApplicationIcon(it).toBitmap(112, 112, Bitmap.Config.ARGB_8888).asImageBitmap() }
                } catch (_: Throwable) { null }
                val shot = snapshot(svc, cls, taskId, lowRes = out.size >= FULL_SNAPSHOTS)
                out += RecentTask(taskId, pkg, label, icon, shot)
            }
            out
        } catch (t: Throwable) {
            Log.w(TAG, "load failed", t)
            reset()
            null
        }
    }

    /**
     * Is there a task of [pkg] in Recents? `null` when that cannot be asked (no Shizuku). An app swiped away in the
     * phone's own Recents has no task any more, and its old picture must not be shown when it is opened again.
     */
    suspend fun hasTask(pkg: String): Boolean? = withContext(Dispatchers.IO) {
        if (!Shell.available()) return@withContext null
        try {
            val svc = binder() ?: return@withContext null
            val cls = atmClass ?: return@withContext null
            val intType = Int::class.javaPrimitiveType
            val get = cls.getMethod("getRecentTasks", intType, intType, intType)
            val slice = get.invoke(svc, MAX_TASKS * 2, RECENT_IGNORE_UNAVAILABLE, android.os.Process.myUid() / 100000)
                ?: return@withContext null
            val raw = slice.javaClass.getMethod("getList").invoke(slice) as? List<*> ?: return@withContext null
            raw.any { info ->
                if (info == null) return@any false
                val base = info.field("baseIntent") as? Intent
                val component = base?.component ?: (info.field("topActivity") as? ComponentName)
                (component?.packageName ?: base?.`package`) == pkg
            }
        } catch (t: Throwable) {
            Log.w(TAG, "hasTask failed", t)
            null
        }
    }

    /**
     * The system's own last picture of [pkg]'s task (needs Shizuku, like the app switcher), or null.
     * Used to open an app that Hoisly never saw in front (for example one opened before Hoisly started).
     */
    suspend fun snapshotOf(pkg: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!Shell.available()) return@withContext null
        try {
            val svc = binder() ?: return@withContext null
            val cls = atmClass ?: return@withContext null
            val intType = Int::class.javaPrimitiveType
            val get = cls.getMethod("getRecentTasks", intType, intType, intType)
            val slice = get.invoke(svc, MAX_TASKS * 2, RECENT_IGNORE_UNAVAILABLE, android.os.Process.myUid() / 100000)
                ?: return@withContext null
            val raw = slice.javaClass.getMethod("getList").invoke(slice) as? List<*> ?: return@withContext null
            for (info in raw) {
                if (info == null) continue
                val taskId = (info.field("taskId") as? Int) ?: continue
                if (taskId < 0) continue
                val base = info.field("baseIntent") as? Intent
                val component = base?.component ?: (info.field("topActivity") as? ComponentName)
                if ((component?.packageName ?: base?.`package`) != pkg) continue
                return@withContext snapshot(svc, cls, taskId, lowRes = false)
            }
            null
        } catch (t: Throwable) {
            Log.w(TAG, "snapshotOf failed", t)
            null
        }
    }

    private fun snapshot(svc: Any, cls: Class<*>, taskId: Int, lowRes: Boolean): ImageBitmap? {
        return try {
            val m = cls.methods.firstOrNull { it.name == "getTaskSnapshot" } ?: return null
            val snap = when (m.parameterTypes.size) {
                2 -> m.invoke(svc, taskId, lowRes)
                3 -> m.invoke(svc, taskId, lowRes, true)
                else -> null
            } ?: return null
            val buffer = snap.javaClass.getMethod("getHardwareBuffer").invoke(snap) as? HardwareBuffer ?: return null
            val space = try { snap.javaClass.getMethod("getColorSpace").invoke(snap) as? ColorSpace } catch (_: Throwable) { null }
            Bitmap.wrapHardwareBuffer(buffer, space)?.asImageBitmap()
        } catch (t: Throwable) {
            Log.d(TAG, "no snapshot for $taskId: ${t.javaClass.simpleName}")
            null
        }
    }

    /**
     * Packages that "Clear all" must never close: Hoisly itself (removing its task can take the accessibility service
     * down with it), Shizuku, and every other app whose accessibility service is switched on.
     */
    fun protectedPackages(context: Context): Set<String> {
        val out = HashSet<String>()
        out += context.packageName
        out += "moe.shizuku.privileged.api"
        runCatching {
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            enabled.split(':').forEach { ComponentName.unflattenFromString(it)?.packageName?.let(out::add) }
        }
        return out
    }

    /** Swipe-away: removes the task from Recents and closes it. */
    suspend fun remove(taskId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val svc = binder() ?: return@withContext false
            val cls = atmClass ?: return@withContext false
            cls.getMethod("removeTask", Int::class.javaPrimitiveType).invoke(svc, taskId) as? Boolean ?: true
        } catch (t: Throwable) {
            Log.w(TAG, "remove $taskId failed", t)
            reset()
            false
        }
    }

    /** Brings the task itself (not just the app) to the front. */
    suspend fun open(taskId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val svc = binder() ?: return@withContext false
            val cls = atmClass ?: return@withContext false
            val m = cls.getMethod("startActivityFromRecents", Int::class.javaPrimitiveType, Bundle::class.java)
            val code = m.invoke(svc, taskId, null) as? Int ?: -1
            code >= 0
        } catch (t: Throwable) {
            Log.w(TAG, "open $taskId failed", t)
            reset()
            false
        }
    }
}
