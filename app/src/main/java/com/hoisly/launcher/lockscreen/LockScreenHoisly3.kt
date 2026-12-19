package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.widgets.LOCK_H3_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.lockInk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Hoisly 3: the same lock screen as Hoisly 1 (notifications, music, battery widget, shortcuts, flashlight / camera), but the
 * look is a simple solid red SF bold one: the date on top, the clock, and a row of three widgets right under the clock.
 *
 * All numbers come from the reference screenshot (736 x 1308 px, scaled to the 390 dp wide layout of the lock screen).
 */
internal object Hoisly3Layout {
    /** The silver of the date, clock and widgets (the clock uses the Hoisly silver gradient). A colour picked in the lock-screen editor replaces it. */
    val SILVER = Color(0xFFD5D7DC)

    /** Clock width as a fraction of the screen width, and its height / width ratio (digits of "10:49" in the reference). */
    const val CLOCK_WIDTH = 0.585f
    const val CLOCK_ASPECT = 0.314f

    /** Space between the date and the clock, and between the clock and the widget row (dp on the 390 dp layout). */
    const val DATE_GAP_DP = 16
    const val WIDGET_GAP_DP = 32

    val ROW_HEIGHT = 60.dp

    /** Horizontal positions, as fractions of the screen width: left edge of the countdown, centre of the ring and of the prayer time. */
    const val LEFT_X = 0.088f
    const val RING_CENTER_X = 0.611f
    const val PRAYER_CENTER_X = 0.835f
    val RING_SIZE = 58.dp
    val PRAYER_WIDTH = 72.dp
}

/** SF (the iOS system font) in the three weights Hoisly 3 uses. */
internal val Hoisly3Font = FontFamily(
    Font(R.font.ios_sf_regular, FontWeight.Normal),
    Font(R.font.ios_sf_medium, FontWeight.Medium),
    Font(R.font.ios_sf_bold, FontWeight.Bold),
)

/** The texts of the three Hoisly 3 widgets. Every one of them can be edited in the lock-screen editor. */
data class Hoisly3Widget(
    /** Countdown: big number, the small text next to it, the title and the line under it. */
    val days: String = "72",
    val daysLabel: String = "days to go",
    val title: String = "Bahrain GP",
    val subtitle: String = "March 02, 20:00",
    /** Ring: top text, the number, the small unit next to the number and the bottom text. */
    val ringTop: String = "SAI",
    val ringValue: String = "200",
    val ringUnit: String = "PTS",
    val ringBottom: String = "P07",
    /** Prayer time: the name and the time. */
    val prayer: String = "Dhuhr",
    val prayerTime: String = "12:33",
) {
    fun normalized() = Hoisly3Widget(
        days.take(MAX_H3_TEXT), daysLabel.take(MAX_H3_TEXT), title.take(MAX_H3_TEXT), subtitle.take(MAX_H3_TEXT),
        ringTop.take(MAX_H3_TEXT), ringValue.take(MAX_H3_TEXT), ringUnit.take(MAX_H3_TEXT), ringBottom.take(MAX_H3_TEXT),
        prayer.take(MAX_H3_TEXT), prayerTime.take(MAX_H3_TEXT),
    )
}

/** Longest text a Hoisly 3 field accepts. */
const val MAX_H3_TEXT = 22

/** Saved texts of the Hoisly 3 widgets (kept in their own small preferences file). */
object Hoisly3WidgetPrefs {
    private const val FILE = "hoisly3_widget"
    private val mutable = MutableStateFlow(Hoisly3Widget())
    val state: StateFlow<Hoisly3Widget> = mutable
    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = Hoisly3Widget()
        mutable.value = Hoisly3Widget(
            days = p.getString("days", d.days) ?: d.days,
            daysLabel = p.getString("days_label", d.daysLabel) ?: d.daysLabel,
            title = p.getString("title", d.title) ?: d.title,
            subtitle = p.getString("subtitle", d.subtitle) ?: d.subtitle,
            ringTop = p.getString("ring_top", d.ringTop) ?: d.ringTop,
            ringValue = p.getString("ring_value", d.ringValue) ?: d.ringValue,
            ringUnit = p.getString("ring_unit", d.ringUnit) ?: d.ringUnit,
            ringBottom = p.getString("ring_bottom", d.ringBottom) ?: d.ringBottom,
            prayer = p.getString("prayer", d.prayer) ?: d.prayer,
            prayerTime = p.getString("prayer_time", d.prayerTime) ?: d.prayerTime,
        ).normalized()
        initialized = true
    }

    @Synchronized
    fun update(context: Context, change: (Hoisly3Widget) -> Hoisly3Widget) {
        init(context)
        val n = change(mutable.value).normalized()
        if (n == mutable.value) return
        mutable.value = n
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("days", n.days).putString("days_label", n.daysLabel)
            .putString("title", n.title).putString("subtitle", n.subtitle)
            .putString("ring_top", n.ringTop).putString("ring_value", n.ringValue)
            .putString("ring_unit", n.ringUnit).putString("ring_bottom", n.ringBottom)
            .putString("prayer", n.prayer).putString("prayer_time", n.prayerTime)
            .apply()
    }
}

private fun h3Text(size: Float, weight: FontWeight) =
    TextStyle(fontFamily = Hoisly3Font, fontWeight = weight, fontSize = size.sp, textAlign = TextAlign.Center)

/**
 * The widget row under the Hoisly 3 clock: the countdown on the left ("72 days to go / Bahrain GP / March 02, 20:00"),
 * the points ring in the middle and the prayer time on the right. [onBounds] reports the area the three widgets cover so
 * the lock-screen editor can frame it.
 */
@Composable
internal fun Hoisly3WidgetRow(
    widget: Hoisly3Widget,
    modifier: Modifier = Modifier,
    onBounds: (Rect) -> Unit = {},
    defaultInk: Color = Hoisly3Layout.SILVER,
    /** Fixed colour (the gallery pictures); null = the colour picked for the slot, else [defaultInk]. */
    ink: Color? = null,
) {
    val ink = ink ?: lockInk(LOCK_H3_WIDGET_COLOR_ID) ?: defaultInk
    BoxWithConstraints(modifier.fillMaxWidth().height(Hoisly3Layout.ROW_HEIGHT)) {
        val w = maxWidth
        // Invisible marker: the rectangle the editor draws its frame around.
        Spacer(
            Modifier.align(Alignment.CenterStart).offset(x = w * Hoisly3Layout.LEFT_X)
                .size(w * (1f - 2f * Hoisly3Layout.LEFT_X), Hoisly3Layout.ROW_HEIGHT)
                .onGloballyPositioned { onBounds(it.boundsInRoot()) },
        )
        Hoisly3Countdown(widget, ink, Modifier.align(Alignment.CenterStart).offset(x = w * Hoisly3Layout.LEFT_X))
        Hoisly3Ring(
            widget, ink,
            Modifier.align(Alignment.CenterStart).offset(x = w * Hoisly3Layout.RING_CENTER_X - Hoisly3Layout.RING_SIZE / 2f),
        )
        Hoisly3Prayer(
            widget, ink,
            Modifier.align(Alignment.CenterStart).offset(x = w * Hoisly3Layout.PRAYER_CENTER_X - Hoisly3Layout.PRAYER_WIDTH / 2f),
        )
    }
}

/** The countdown widget ("72 days to go / Bahrain GP / March 02, 20:00"). Usable on its own in any widget slot. */
@Composable
internal fun Hoisly3Countdown(widget: Hoisly3Widget, ink: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(widget.days, color = ink, style = h3Text(33f, FontWeight.Bold).copy(textAlign = TextAlign.Start), maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Column {
                Text(widget.daysLabel, color = ink.copy(alpha = 0.85f), style = h3Text(11f, FontWeight.Medium).copy(textAlign = TextAlign.Start), maxLines = 1)
                Text(widget.title, color = ink, style = h3Text(13.5f, FontWeight.Bold).copy(textAlign = TextAlign.Start), maxLines = 1)
            }
        }
        Text(widget.subtitle, color = ink.copy(alpha = 0.85f), style = h3Text(10.5f, FontWeight.Medium).copy(textAlign = TextAlign.Start), maxLines = 1)
    }
}

/** The thin ring with the points inside. Usable on its own in any widget slot. */
@Composable
internal fun Hoisly3Ring(widget: Hoisly3Widget, ink: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(Hoisly3Layout.RING_SIZE), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(Hoisly3Layout.RING_SIZE)) {
            val stroke = 1.2.dp.toPx()
            val inset = stroke / 2f + 1.dp.toPx()
            val arcSize = Size(size.width - 2f * inset, size.height - 2f * inset)
            drawArc(ink.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(ink.copy(alpha = 0.9f), -90f, 252f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(widget.ringTop, color = ink, style = h3Text(9.5f, FontWeight.Bold), maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(widget.ringValue, color = ink, style = h3Text(14f, FontWeight.Bold), maxLines = 1)
                Spacer(Modifier.width(1.5.dp))
                Text(widget.ringUnit, color = ink.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 1.dp), style = h3Text(6.5f, FontWeight.Bold), maxLines = 1)
            }
            Text(widget.ringBottom, color = ink, style = h3Text(10f, FontWeight.Bold), maxLines = 1)
        }
    }
}

/** The prayer time (crescent, name and time). Usable on its own in any widget slot. */
@Composable
internal fun Hoisly3Prayer(widget: Hoisly3Widget, ink: Color, modifier: Modifier = Modifier) {
    Column(modifier.width(Hoisly3Layout.PRAYER_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
        Crescent(ink, Modifier.size(11.dp))
        Spacer(Modifier.height(2.dp))
        Text(widget.prayer, color = ink, style = h3Text(15f, FontWeight.Medium), maxLines = 1)
        Text(widget.prayerTime, color = ink, style = h3Text(14f, FontWeight.Normal), maxLines = 1)
    }
}

@Composable
private fun Crescent(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(size.width / 2f - r, size.height / 2f - r), Size(2f * r, 2f * r))) }
        val bite = Path().apply {
            val br = r * 0.82f
            addOval(androidx.compose.ui.geometry.Rect(Offset(size.width / 2f + r * 0.40f - br, size.height / 2f - r * 0.30f - br), Size(2f * br, 2f * br)))
        }
        drawPath(Path.combine(PathOperation.Difference, moon, bite), color)
    }
}

/**
 * The editor tile of the Hoisly 3 widget row (opened by tapping the row in the lock-screen edit mode): every number and small
 * text of the three widgets is a text field. It goes into the shared colour panel ([ink] is that panel's text colour), so the
 * colour of the widgets is changed right above it.
 */
@Composable
internal fun Hoisly3WidgetEditor(ink: Color, widget: Hoisly3Widget, onChange: ((Hoisly3Widget) -> Hoisly3Widget) -> Unit) {
    // Bumped by "Atur ulang" so the fields read the default texts again.
    var resetToken by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Teks widget Hoisly 3", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Atur ulang", color = ink, fontSize = 14.sp,
                modifier = Modifier.clickable { onChange { Hoisly3Widget() }; resetToken++ }.padding(8.dp),
            )
        }
        key(resetToken) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 230.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Group("Hitung mundur", ink)
                Field("Angka", widget.days, ink) { v -> onChange { it.copy(days = v) } }
                Field("Teks kecil", widget.daysLabel, ink) { v -> onChange { it.copy(daysLabel = v) } }
                Field("Judul", widget.title, ink) { v -> onChange { it.copy(title = v) } }
                Field("Baris bawah", widget.subtitle, ink) { v -> onChange { it.copy(subtitle = v) } }
                Group("Ring poin", ink)
                Field("Atas", widget.ringTop, ink) { v -> onChange { it.copy(ringTop = v) } }
                Field("Angka", widget.ringValue, ink) { v -> onChange { it.copy(ringValue = v) } }
                Field("Satuan", widget.ringUnit, ink) { v -> onChange { it.copy(ringUnit = v) } }
                Field("Bawah", widget.ringBottom, ink) { v -> onChange { it.copy(ringBottom = v) } }
                Group("Waktu sholat", ink)
                Field("Nama", widget.prayer, ink) { v -> onChange { it.copy(prayer = v) } }
                Field("Jam", widget.prayerTime, ink) { v -> onChange { it.copy(prayerTime = v) } }
            }
        }
    }
}

@Composable
private fun Group(label: String, ink: Color) {
    Text(label, color = ink.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Field(label: String, value: String, ink: Color, onValue: (String) -> Unit) {
    // The text is held here while typing (the saved value follows), so the cursor never jumps.
    var text by remember { mutableStateOf(value) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ink, fontSize = 14.sp, modifier = Modifier.width(96.dp))
        BasicTextField(
            value = text,
            onValueChange = { v -> val t = v.take(MAX_H3_TEXT); text = t; onValue(t) },
            singleLine = true,
            textStyle = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(ink),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
