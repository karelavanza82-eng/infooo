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
