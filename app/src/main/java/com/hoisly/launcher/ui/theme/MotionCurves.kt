package com.hoisly.launcher.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * MOTION CURVES: the editable animation system of Hoisly.
 *
 * Every animation that can be tuned is a TARGET (TargetDef). A target has one or more PROPERTIES (PropDef): position,
 * width, corner radius, scale, blur, alpha... Each property owns its own CURVE (Bezier with free overshoot, Spring
 * with stiffness + damping, or Linear), a from/to range, a delay and a duration. Nothing here is a "preset": the
 * presets in the editor only fill in the numbers, the numbers are what runs.
 *
 * Defaults reproduce the values that were hard coded before, so an untouched install animates exactly as before.
 * Only edited properties are stored (SharedPreferences "hoisly_motion_curves").
 */

enum class CurveType(val label: String) { Bezier("Bezier"), Spring("Spring"), Linear("Linear") }

/** One easing curve. Maps normalised time u (0..1) to progress (0..1, may leave that range = overshoot). */
data class Curve(
    val type: CurveType = CurveType.Bezier,
    val x1: Float = 0.4f,
    val y1: Float = 0f,
    val x2: Float = 0.2f,
    val y2: Float = 1f,
    /** Spring: Compose stiffness (omega = sqrt(stiffness) rad/s), mass 1. */
    val stiffness: Float = 300f,
    /** Spring: damping ratio (< 1 bounces, 1 = critical, > 1 = slow and heavy). */
    val damping: Float = 0.8f,
) {
    private val omega: Float get() = sqrt(stiffness.coerceAtLeast(1f))
    private val zeta: Float get() = damping.coerceIn(0.05f, 4f)

    /** Step response of the spring at [t] seconds (rest 0 -> target 1). */
    private fun response(t: Float): Float {
        val w = omega
        val z = zeta
        return when {
            z < 0.999f -> {
                val wd = w * sqrt(1f - z * z)
                val k = z * w
                1f - exp(-k * t) * (cos(wd * t) + (k / wd) * sin(wd * t))
            }
            z <= 1.001f -> {
                val x = w * t
                1f - exp(-x) * (1f + x)
            }
            else -> {
                val s = sqrt(z * z - 1f)
                val r1 = -w * (z - s)
                val r2 = -w * (z + s)
                1f - (r2 * exp(r1 * t) - r1 * exp(r2 * t)) / (r2 - r1)
            }
        }
    }

    /** Seconds until the spring is visually at rest (envelope < 0.2 %). */
    val settleSec: Float by lazy {
        val w = omega
        val z = zeta
        val s = if (z < 0.999f) {
            ln(500f / sqrt(1f - z * z)) / (z * w)
        } else {
            var t = 0f
            while (t < 6f && response(t) < 0.998f) t += 0.01f
            t
        }
        s.coerceIn(0.08f, 4f)
    }

    private val endValue: Float by lazy { response(settleSec) }

    /** Natural duration of a spring in ms. */
    val settleMs: Int get() = (settleSec * 1000f).roundToInt()

    private fun cub(t: Float, a: Float, b: Float): Float {
        val i = 1f - t
        return 3f * a * t * i * i + 3f * b * t * t * i + t * t * t
    }

    private fun bezierAt(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        val cx1 = x1.coerceIn(0f, 1f)
        val cx2 = x2.coerceIn(0f, 1f)
        var lo = 0f
        var hi = 1f
        var t = x
        for (n in 0 until 18) {
            val xt = cub(t, cx1, cx2)
            if (xt < x) lo = t else hi = t
            t = (lo + hi) * 0.5f
        }
        return cub(t, y1, y2)
    }

    /** Progress at normalised time [u]. Exactly 0 at u = 0 and exactly 1 at u = 1 for every curve type. */
    fun at(u: Float): Float {
        val f = u.coerceIn(0f, 1f)
        return when (type) {
            CurveType.Linear -> f
            CurveType.Bezier -> bezierAt(f)
            CurveType.Spring -> response(f * settleSec) + (1f - endValue) * f * f * f
        }
    }

    fun encode(): String = when (type) {
        CurveType.Linear -> "l"
        CurveType.Bezier -> "b:$x1,$y1,$x2,$y2"
        CurveType.Spring -> "s:$stiffness,$damping"
    }

    companion object {
        val Linear = Curve(CurveType.Linear)
        fun bezier(x1: Float, y1: Float, x2: Float, y2: Float) = Curve(CurveType.Bezier, x1, y1, x2, y2)
        fun spring(stiffness: Float, damping: Float) = Curve(CurveType.Spring, stiffness = stiffness, damping = damping)

        fun decode(s: String): Curve? = runCatching {
            when {
                s == "l" -> Linear
                s.startsWith("b:") -> s.substring(2).split(",").map { it.toFloat() }.let { bezier(it[0], it[1], it[2], it[3]) }
                s.startsWith("s:") -> s.substring(2).split(",").map { it.toFloat() }.let { spring(it[0], it[1]) }
                else -> null
            }
        }.getOrNull()
    }
}

/** A curve plus what it drives: value goes from [from] to [to] after [delayMs], over [durMs] (springs use their own length). */
data class PropMotion(
    val curve: Curve,
    val from: Float,
    val to: Float,
    val delayMs: Int = 0,
    val durMs: Int = 300,
) {
    val effDurMs: Int get() = if (curve.type == CurveType.Spring) curve.settleMs else durMs.coerceAtLeast(1)
    val endMs: Int get() = delayMs + effDurMs

    fun valueAtMs(ms: Float): Float {
        val u = (ms - delayMs) / effDurMs
        if (u <= 0f) return from
        if (u >= 1f) return to
        return from + (to - from) * curve.at(u)
    }

    fun encode(): String = "${curve.encode()};$from;$to;$delayMs;$durMs"

    companion object {
        fun decode(s: String): PropMotion? = runCatching {
            val p = s.split(";")
            PropMotion(Curve.decode(p[0]) ?: return null, p[1].toFloat(), p[2].toFloat(), p[3].toInt(), p[4].toInt())
        }.getOrNull()
    }
}

/** A curve as a Compose [Easing], so any Animatable / tween can run it. */
class CurveEasing(private val curve: Curve) : Easing {
    override fun transform(fraction: Float): Float = curve.at(fraction)
}

enum class Fmt {
    Plain, Percent, Dp, Deg, Mult, Sec;

    fun show(v: Float): String = when (this) {
        Plain -> "%.2f".format(v)
        Percent -> "${(v * 100f).roundToInt()}%"
        Dp -> "${v.roundToInt()} dp"
        Deg -> "%.1f°".format(v)
        Mult -> "%.2f×".format(v)
        Sec -> "%.2f s".format(v)
    }
}

/** How a property is previewed on the stage of the editor. */
enum class Role { None, Scale, Alpha, TranslateX, TranslateY, Rotation, Blur }

/** Which live preview the editor shows for a target. */
enum class PreviewKind { PhoneApp, Surface, Press, Slide, Fade, Toggle, Lock, Dock, Generic }

class PropDef(
    val id: String,
    val label: String,
    val info: String,
    val def: PropMotion,
    val min: Float,
    val max: Float,
    val fmt: Fmt = Fmt.Plain,
    /** false = a plain number (uses [PropMotion.to]); true = a full curve with range, delay and duration. */
    val hasCurve: Boolean = true,
    val role: Role = Role.None,
)

class TargetDef(
    val id: String,
    val label: String,
    val group: String,
    val info: String,
    val props: List<PropDef>,
    val preview: PreviewKind,
)

/** Ready-made starting points; they only fill in numbers. */
object CurvePresets {
    val all: List<Pair<String, Curve>> = listOf(
        "Linear" to Curve.Linear,
        "Ease" to Curve.bezier(0.25f, 0.1f, 0.25f, 1f),
        "Ease in" to Curve.bezier(0.42f, 0f, 1f, 1f),
        "Ease out" to Curve.bezier(0f, 0f, 0.58f, 1f),
        "Ease in-out" to Curve.bezier(0.42f, 0f, 0.58f, 1f),
        "Material" to Curve.bezier(0.4f, 0f, 0.2f, 1f),
        "iOS" to Curve.bezier(0.2f, 0.9f, 0.25f, 1f),
        "Snappy" to Curve.bezier(0.3f, 0f, 0f, 1f),
        "Overshoot" to Curve.bezier(0.34f, 1.56f, 0.64f, 1f),
        "Anticipate" to Curve.bezier(0.36f, -0.56f, 0.66f, 1f),
        "Soft spring" to Curve.spring(220f, 0.9f),
        "Bouncy spring" to Curve.spring(300f, 0.55f),
        "Stiff spring" to Curve.spring(700f, 0.85f),
        "Jelly" to Curve.spring(180f, 0.32f),
    )
}

object MotionCurves {
    private const val PREFS = "hoisly_motion_curves"
    private const val K_FOLLOW = "follow_speed"

    private var prefs: SharedPreferences? = null

    /** Bumped on every edit so composables that read it redraw; the animation code itself reads the maps below. */
    var version by mutableIntStateOf(0)
        private set

    @Volatile private var overrides: Map<String, PropMotion> = emptyMap()
    @Volatile private var speeds: Map<String, Float> = emptyMap()
    @Volatile var followGlobalSpeed: Boolean = true
        private set

    val defs: List<TargetDef> by lazy { MotionRegistry.build() }
    private val byId: Map<String, TargetDef> by lazy { defs.associateBy { it.id } }
    private val defaults: Map<String, PropMotion> by lazy {
        buildMap { defs.forEach { t -> t.props.forEach { p -> put("${t.id}.${p.id}", p.def) } } }
    }

    fun target(id: String): TargetDef? = byId[id]

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = sp
        val o = HashMap<String, PropMotion>()
        val s = HashMap<String, Float>()
        for ((k, v) in sp.all) {
            when {
                k.startsWith("p:") && v is String -> PropMotion.decode(v)?.let { o[k.substring(2)] = it }
                k.startsWith("s:") && v is Float -> s[k.substring(2)] = v
            }
        }
        overrides = o
        speeds = s
        followGlobalSpeed = sp.getBoolean(K_FOLLOW, true)
        version++
    }

    // ---- reading (hot path: no allocation) ----

    /** The motion of "target.prop": the edited one, or the built-in default. */
    fun prop(key: String): PropMotion = overrides[key] ?: defaults.getValue(key)

    /** A plain-number property (value-only). */
    fun value(key: String): Float = prop(key).to

    /** Speed multiplier of a whole target (1 = as built, 2 = twice as fast). */
    fun speed(target: String): Float = speeds[target] ?: 1f

    /** Value of "target.prop" at [rawMs] on the target's own (un-sped) clock. */
    fun valueAtMs(key: String, rawMs: Float): Float = prop(key).valueAtMs(rawMs)

    /** Real length (ms) of a multi-property target: the last property to finish, divided by the target speed. */
    fun totalMs(target: String): Int {
        val t = byId[target] ?: return 300
        var end = 0
        for (p in t.props) if (p.hasCurve) end = maxOf(end, prop("$target.${p.id}").endMs)
        return (end / speed(target)).roundToInt().coerceAtLeast(1)
    }

    /** Un-sped length of a multi-property target. */
    fun rawTotalMs(target: String): Int {
        val t = byId[target] ?: return 300
        var end = 0
        for (p in t.props) if (p.hasCurve) end = maxOf(end, prop("$target.${p.id}").endMs)
        return end.coerceAtLeast(1)
    }

    fun isCustom(key: String): Boolean = overrides.containsKey(key)
    fun isTargetCustom(target: String): Boolean =
        speeds.containsKey(target) || overrides.keys.any { it.startsWith("$target.") }

    val anyCustom: Boolean get() = overrides.isNotEmpty() || speeds.isNotEmpty()

    /**
     * Spec for single-curve targets (the "motion" property). Untouched targets return [default] itself, so nothing
     * changes until a curve is edited. [stiffScale] / [durScale] are the global speed multipliers the caller used for
     * its default; they are applied to an edited curve only while [followGlobalSpeed] is on.
     */
    fun <T> spec(target: String, default: FiniteAnimationSpec<T>, stiffScale: Float = 1f, durScale: Float = 1f): FiniteAnimationSpec<T> {
        val pm = overrides["$target.motion"] ?: return default
        val sp = speed(target)
        val ss = if (followGlobalSpeed) stiffScale else 1f
        val ds = if (followGlobalSpeed) durScale else 1f
        val c = pm.curve
        return when (c.type) {
            CurveType.Spring -> spring(
                dampingRatio = c.damping.coerceIn(0.05f, 4f),
                stiffness = (c.stiffness * ss * sp * sp).coerceAtLeast(1f),
            )
            CurveType.Bezier -> tween(
                durationMillis = (pm.durMs * ds / sp).roundToInt().coerceAtLeast(1),
                delayMillis = (pm.delayMs * ds / sp).roundToInt().coerceAtLeast(0),
                easing = CubicBezierEasing(c.x1.coerceIn(0f, 1f), c.y1, c.x2.coerceIn(0f, 1f), c.y2),
            )
            CurveType.Linear -> tween(
                durationMillis = (pm.durMs * ds / sp).roundToInt().coerceAtLeast(1),
                delayMillis = (pm.delayMs * ds / sp).roundToInt().coerceAtLeast(0),
                easing = LinearEasing,
            )
        }
    }

    /** Duration in ms of a single-curve tween target (edited value, or [defaultMs]). */
    fun tweenMs(target: String, defaultMs: Int): Int {
        val pm = overrides["$target.motion"] ?: return defaultMs
        return (pm.effDurMs / speed(target)).roundToInt().coerceAtLeast(1)
    }

    // ---- writing ----

    @Synchronized
    fun setProp(key: String, pm: PropMotion) {
        val def = defaults[key] ?: return
        val clean = pm.copy(
            curve = pm.curve.copy(
                x1 = pm.curve.x1.coerceIn(0f, 1f),
                x2 = pm.curve.x2.coerceIn(0f, 1f),
                y1 = pm.curve.y1.coerceIn(-2f, 3f),
                y2 = pm.curve.y2.coerceIn(-2f, 3f),
                stiffness = pm.curve.stiffness.coerceIn(20f, 3000f),
                damping = pm.curve.damping.coerceIn(0.1f, 3f),
            ),
            delayMs = pm.delayMs.coerceIn(0, 3000),
            durMs = pm.durMs.coerceIn(1, 4000),
        )
        if (clean == def) {
            resetProp(key)
            return
        }
        overrides = overrides + (key to clean)
        prefs?.edit()?.putString("p:$key", clean.encode())?.apply()
        version++
    }

    @Synchronized
    fun resetProp(key: String) {
        if (!overrides.containsKey(key)) return
        overrides = overrides - key
        prefs?.edit()?.remove("p:$key")?.apply()
        version++
    }

    @Synchronized
    fun setSpeed(target: String, value: Float) {
        val v = value.coerceIn(0.2f, 4f)
        if (abs(v - 1f) < 0.005f) {
            if (speeds.containsKey(target)) {
                speeds = speeds - target
                prefs?.edit()?.remove("s:$target")?.apply()
            }
        } else {
            speeds = speeds + (target to v)
            prefs?.edit()?.putFloat("s:$target", v)?.apply()
        }
        version++
    }

    @Synchronized
    fun resetTarget(target: String) {
        val keys = overrides.keys.filter { it.startsWith("$target.") }
        overrides = overrides - keys.toSet()
        speeds = speeds - target
        prefs?.edit()?.apply {
            keys.forEach { remove("p:$it") }
            remove("s:$target")
        }?.apply()
        version++
    }

    @Synchronized
    fun resetAll() {
        overrides = emptyMap()
        speeds = emptyMap()
        prefs?.edit()?.clear()?.putBoolean(K_FOLLOW, followGlobalSpeed)?.apply()
        version++
    }

    @Synchronized
    fun setFollowGlobalSpeed(on: Boolean) {
        followGlobalSpeed = on
        prefs?.edit()?.putBoolean(K_FOLLOW, on)?.apply()
        version++
    }

    /** Share string for all edits (copy/paste between devices). */
    fun exportCode(): String {
        val sb = StringBuilder("HMC1")
        overrides.toSortedMap().forEach { (k, v) -> sb.append('\n').append("p|").append(k).append('|').append(v.encode()) }
        speeds.toSortedMap().forEach { (k, v) -> sb.append('\n').append("s|").append(k).append('|').append(v) }
        return sb.toString()
    }

    /** Returns how many entries were applied; 0 if the text is not a Hoisly motion code. */
    fun importCode(text: String): Int {
        val lines = text.trim().lines()
        if (lines.firstOrNull()?.trim() != "HMC1") return 0
        var n = 0
        for (l in lines.drop(1)) {
            val p = l.trim().split("|")
            if (p.size != 3) continue
            when (p[0]) {
                "p" -> if (defaults.containsKey(p[1])) PropMotion.decode(p[2])?.let { setProp(p[1], it); n++ }
                "s" -> if (byId.containsKey(p[1])) p[2].toFloatOrNull()?.let { setSpeed(p[1], it); n++ }
            }
        }
        return n
    }
}
