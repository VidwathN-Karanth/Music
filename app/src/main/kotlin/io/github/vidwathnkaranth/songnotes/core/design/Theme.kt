package io.github.vidwathnkaranth.songnotes.core.design

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.settings.Look

/** Every colour in the app. Values come from the approved screens in `design/`. */
@Immutable
data class Palette(
    val dark: Boolean,
    val background: Color,
    val card: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val line: Color,
    val sheet2: Color,
    val sheet3: Color,
    val sheetEdge: Color,
    val record: Color,
)

val DarkStage = Palette(
    dark = true, background = Color(0xFF0F0F11), card = Color(0xFF1C1C20), text = Color(0xFFF3EFE6),
    muted = Color(0xFFA8A39A), accent = Color(0xFFD4AF6A), onAccent = Color(0xFF1A1408), line = Color(0xFF2C2B30),
    sheet2 = Color(0xFFA39D90), sheet3 = Color(0xFF66625A), sheetEdge = Color.Transparent, record = Color(0xFFF0665C),
)

val Manuscript = Palette(
    dark = false, background = Color(0xFFFAF6EC), card = Color(0xFFFFFFFF), text = Color(0xFF1C1A17),
    muted = Color(0xFF6A645A), accent = Color(0xFF7A1F2B), onAccent = Color(0xFFFFF8EE), line = Color(0xFFE2DACA),
    sheet2 = Color(0xFFE9E1CF), sheet3 = Color(0xFFD8CEB8), sheetEdge = Color(0xFFDDD4C1), record = Color(0xFFB3261E),
)

/** The reader looks the same in both themes, because a dark surround keeps attention on the page. */
object Stage {
    val background = Color.Black
    val text = Color(0xFFF3EFE6)
    val muted = Color(0xFFB5B0A6)
    val accent = Color(0xFFD4AF6A)
    val onAccent = Color(0xFF1A1408)
    val panel = Color(0xFF26252A)
    val panelInset = Color(0xFF17161A)
    val track = Color(0xFF3A393F)
    val record = Color(0xFFF0665C)
    val paper = Color(0xFFFBFAF5)
    val nightPaper = Color(0xFF16161A)
    val shade = Color.Black
    val shine = Color.White
    val foldLight = Color(0xFFEFEADC)
    val foldDark = Color(0xFFC9C1AD)
    val veil = Color(0xB3000000)
    val desk = Color(0xFF3A2C22)
    val cropHandle = Color(0xFFF2C873)
    val cropEdge = Color(0xFF141210)
    val removed = Color(0xFFE0457B)
    val pen = Color(0xFF1D2A52)
    val redPen = Color(0xFF7A1F2B)

    /** Dark pages: flips lightness and keeps the colour, so red ink stays red on black. */
    val nightFilter: ColorFilter = run {
        val r = -2 * .2126f; val g = -2 * .7152f; val b = -2 * .0722f
        ColorFilter.colorMatrix(
            ColorMatrix(floatArrayOf(r + 1, g, b, 0f, 255f, r, g + 1, b, 0f, 255f, r, g, b + 1, 0f, 255f, 0f, 0f, 0f, 1f, 0f)),
        )
    }
}

/** Every size in the app, on an 8dp rhythm with 4dp for tight places. */
object Dim {
    val hair = 1.dp
    val stroke = 1.5.dp
    val tab = 3.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val gutter = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val huge = 48.dp

    val touch = 48.dp
    val field = 48.dp
    val button = 56.dp
    val buttonSmall = 46.dp
    val row = 66.dp
    val icon = 24.dp
    val iconSmall = 20.dp
    val dot = 14.dp

    val songCard = 128.dp
    val pageCard = 158.dp
    val pageCardWide = 216.dp
    val sheetStep = 4.dp
    val navBar = 76.dp
    val listPane = 344.dp
    val contentMax = 640.dp
    val medium = 600.dp
    val expanded = 840.dp

    val readerBar = 72.dp
    val readerTools = 88.dp
    val brightness = 72.dp
    val panelMax = 440.dp
    val timerLine = 3.dp
    val cropDot = 12.dp
    val cropReach = 36.dp
    val magnifier = 112.dp
    val editorPanel = 270.dp
    val welcomeArt = 430.dp
}

object Shapes {
    val sheet = RoundedCornerShape(3.dp)
    val tag = RoundedCornerShape(6.dp)
    val segment = RoundedCornerShape(9.dp)
    val row = RoundedCornerShape(10.dp)
    val field = RoundedCornerShape(12.dp)
    val button = RoundedCornerShape(14.dp)
    val panel = RoundedCornerShape(20.dp)
    val pill = RoundedCornerShape(50)
}

/** Durations in milliseconds. */
object Motion {
    const val QUICK = 180
    const val SCREEN = 220
    const val PAGE = 280
}

@OptIn(ExperimentalTextApi::class)
private fun anek(weight: Int) =
    Font(R.font.anek_kannada, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Sans = FontFamily(anek(400), anek(500), anek(600))
val Serif = FontFamily(Font(R.font.tiro_kannada))
val Pen = FontFamily(Font(R.font.kalam_regular), Font(R.font.kalam_bold, FontWeight.Bold))

/** Titles use the serif face, everything else the sans. Both fall back to the phone's Devanagari. */
object Type {
    val hero = TextStyle(fontFamily = Serif, fontSize = 46.sp, lineHeight = 54.sp)
    val heroLocal = TextStyle(fontFamily = Serif, fontSize = 24.sp, lineHeight = 36.sp)
    val app = TextStyle(fontFamily = Serif, fontSize = 34.sp, lineHeight = 44.sp)
    val title = TextStyle(fontFamily = Serif, fontSize = 32.sp, lineHeight = 40.sp)
    val section = TextStyle(fontFamily = Serif, fontSize = 21.sp, lineHeight = 30.sp)
    val number = TextStyle(fontFamily = Serif, fontSize = 20.sp, lineHeight = 24.sp)
    val song = TextStyle(fontFamily = Serif, fontSize = 18.sp, lineHeight = 24.sp)
    val button = TextStyle(fontFamily = Sans, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val tab = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val row = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 23.sp)
    val body = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp)
    val small = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 21.sp)
    val segment = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val pen = TextStyle(fontFamily = Pen, fontSize = 21.sp, lineHeight = 38.sp)
}

private val LocalPalette = staticCompositionLocalOf { DarkStage }
val LocalStillMotion = staticCompositionLocalOf { false }

object Ui {
    val c: Palette @Composable @ReadOnlyComposable get() = LocalPalette.current
}

fun motionIsOff(context: Context) =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

@Composable
fun isDark(look: Look) = when (look) {
    Look.Dark -> true
    Look.Paper -> false
    Look.Phone -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) DarkStage else Manuscript
    val context = LocalContext.current
    val still = remember { motionIsOff(context) }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.accent, onPrimary = p.onAccent, secondary = p.accent, onSecondary = p.onAccent,
        secondaryContainer = p.accent, onSecondaryContainer = p.onAccent,
        primaryContainer = p.accent, onPrimaryContainer = p.onAccent,
        background = p.background, onBackground = p.text, surface = p.background, onSurface = p.text,
        surfaceVariant = p.card, onSurfaceVariant = p.muted, outline = p.muted, outlineVariant = p.line,
        surfaceContainerLowest = p.background, surfaceContainerLow = p.card, surfaceContainer = p.card,
        surfaceContainerHigh = p.card, surfaceContainerHighest = p.line, error = p.record,
    )
    val type = Typography(
        displayLarge = Type.hero, headlineMedium = Type.title, headlineSmall = Type.section, titleLarge = Type.section,
        titleMedium = Type.tab, bodyLarge = Type.body, bodyMedium = Type.body, bodySmall = Type.small,
        labelLarge = Type.segment, labelMedium = Type.small, labelSmall = Type.small,
    )
    CompositionLocalProvider(LocalPalette provides p, LocalStillMotion provides still) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
