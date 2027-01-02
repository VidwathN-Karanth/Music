package io.github.vidwathnkaranth.songnotes.core.design

import io.github.vidwathnkaranth.songnotes.core.model.PenColor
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

/** Every colour in the app. Values come from the approved screens in `design/concert-hall/`. */
@Immutable
data class Palette(
    val dark: Boolean,
    val background: Color,
    /** The stage light at the top of every screen. */
    val glow: Color,
    val card: Color,
    val field: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val line: Color,
    /** The flowing staff lines and their notes. */
    val staff: Color,
    val alert: Color,
    val alertEdge: Color,
    val sheet2: Color,
    val sheet3: Color,
    val sheetEdge: Color,
    val record: Color,
)

val ConcertHall = Palette(
    dark = true, background = Color(0xFF140E10), glow = Color(0xD94A2A18), card = Color(0xFF231A1C), field = Color(0xFF2A2022),
    text = Color(0xFFF8F0E3), muted = Color(0xFFBDAE9F), accent = Color(0xFFE6B867), onAccent = Color(0xFF24160A), line = Color(0xFF3A2C2D),
    staff = Color(0xFFE6B867), alert = Color(0xFF4E1926), alertEdge = Color(0xFF7B2233),
    sheet2 = Color(0xFFA39D90), sheet3 = Color(0xFF66625A), sheetEdge = Color.Transparent, record = Color(0xFFF0665C),
)

val Manuscript = Palette(
    dark = false, background = Color(0xFFFBF5EA), glow = Color(0xCCF1D9AE), card = Color(0xFFFFFFFF), field = Color(0xFFFFFFFF),
    text = Color(0xFF2B1519), muted = Color(0xFF6F5F57), accent = Color(0xFF7B1E2E), onAccent = Color(0xFFFFF6E8), line = Color(0xFFE7DAC3),
    staff = Color(0xFFB07F33), alert = Color(0xFFEFDFD8), alertEdge = Color(0xFF7B1E2E),
    sheet2 = Color(0xFFE9E1CF), sheet3 = Color(0xFFD8CEB8), sheetEdge = Color(0xFFDDD4C1), record = Color(0xFFB3261E),
)

/** The drawn cover of a song: one of these colours, with cream notes in both looks. */
object CoverInk {
    val cream = Color(0xFFFFF1D6)
    val light = Color(0x40FFE2B0)
    val lines = Color(0x6BFFF1D6)
    val video = listOf(Color(0xFFA33246), Color(0xFF4A1320))
    val cloths = listOf(
        Color(0xFF8C2B3E) to Color(0xFF3A0F1A), Color(0xFF2F4C8C) to Color(0xFF121D40), Color(0xFF23695A) to Color(0xFF0B2A25),
        Color(0xFF6A3478) to Color(0xFF28112F), Color(0xFFA8662A) to Color(0xFF40240C), Color(0xFF2C6480) to Color(0xFF0E2836),
    )
}

/** The reader looks the same in both themes, because a dark surround keeps attention on the page. */
object Stage {
    val background = Color.Black
    val text = Color(0xFFF8F0E3)
    val muted = Color(0xFFBDAE9F)
    val accent = Color(0xFFE6B867)
    val onAccent = Color(0xFF24160A)
    val bar = Color(0xFF140E10)
    val panel = Color(0xFF2A1E20)
    val panelInset = Color(0xFF191113)
    val track = Color(0xFF45353A)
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
    /** Marks a page that setlists show. It always lies on paper, so it is the same in both looks. */
    val setlistDot = Color(0xFFD62828)
    val pen = Color(0xFF1D2A52)
    val redPen = Color(0xFF8C2030)
    val lyricPaper = Color(0xFFFFF5E0)
    val lyricInk = Color(0xFF2B1519)
    val lyricMuted = Color(0xFF6F5F57)
    val lyricMark = Color(0x1A8C2030)

    /** The pencil: dark colours only, so they can be read on every paper. */
    fun inkOf(pen: PenColor) = when (pen) {
        PenColor.black -> Color(0xFF17151A)
        PenColor.red -> Color(0xFFB3141E)
        PenColor.blue -> Color(0xFF1B3A8C)
        PenColor.green -> Color(0xFF1B5E34)
    }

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

    /** A held card gets this much smaller on each side, and the cards sway this far. */
    val shrink = 3.dp
    val sway = 1.5.dp

    val touch = 48.dp
    val field = 48.dp
    val button = 56.dp
    val buttonSmall = 46.dp
    val row = 66.dp
    val icon = 24.dp
    val iconSmall = 20.dp
    val dot = 14.dp

    val songCard = 124.dp
    val coverWide = 70.dp
    val coverTall = 54.dp
    val songHead = 232.dp
    val partWide = 34.dp
    val titleDrop = 160.dp
    val none = 0.dp
    val staffHead = 88.dp
    val tick = 20.dp
    val noteWide = 38.dp
    val noteTall = 30.dp
    val pageCard = 158.dp
    val pageCardSmall = 142.dp
    val pageCardWide = 216.dp
    val sheetStep = 4.dp
    val navBar = 80.dp
    val listPane = 344.dp
    val contentMax = 640.dp
    val medium = 600.dp
    val expanded = 840.dp

    val readerBar = 72.dp
    val readerTools = 88.dp
    val brightness = 72.dp
    /** The arrows on stage, big enough to hit without looking. */
    val stageArrow = 76.dp
    val stageArrowIcon = 44.dp
    val scrollBar = 5.dp
    val panelMax = 440.dp
    val timerLine = 3.dp
    val cropDot = 12.dp
    val cropReach = 36.dp
    val magnifier = 112.dp
    val editorPanel = 270.dp
    val welcomeArt = 430.dp
    val playerCover = 380.dp
}

object Shapes {
    val sheet = RoundedCornerShape(3.dp)
    val tag = RoundedCornerShape(6.dp)
    val segment = RoundedCornerShape(12.dp)
    val row = RoundedCornerShape(10.dp)
    val field = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(50)
    val page = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(18.dp)
    val cover = RoundedCornerShape(16.dp)
    val coverSmall = RoundedCornerShape(10.dp)
    val panel = RoundedCornerShape(22.dp)
    val pill = RoundedCornerShape(50)
}

/** Durations in milliseconds. */
object Motion {
    const val QUICK = 180
    const val SCREEN = 220
    const val PAGE = 280
    const val SWAY = 140
    const val BEAT = 420
}

@OptIn(ExperimentalTextApi::class)
private fun cut(font: Int, weight: Int) = Font(font, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Sans = FontFamily(cut(R.font.figtree, 400), cut(R.font.figtree, 500), cut(R.font.figtree, 600))
val Serif = FontFamily(cut(R.font.playfair, 600))
val Pen = FontFamily(Font(R.font.kalam_regular), Font(R.font.kalam_bold, FontWeight.Bold))

/** Titles use the serif face, everything else the sans. Other scripts fall back to the phone's own fonts. */
object Type {
    /** "lnum": digits as tall as capitals. */
    private fun serif(size: Int, line: Int) =
        TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = "lnum")
    val hero = serif(46, 58)
    val app = serif(36, 46)
    val title = serif(33, 42)
    val section = serif(21, 29)
    val song = serif(17, 24)
    /** Written on paper, so it looks the same in both looks. */
    val lyrics = serif(17, 29)
    val number = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val button = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val tab = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val row = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 23.sp)
    val body = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp)
    val small = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 21.sp)
    val segment = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val pen = TextStyle(fontFamily = Pen, fontSize = 21.sp, lineHeight = 38.sp)
}

private val LocalPalette = staticCompositionLocalOf { ConcertHall }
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
    val p = if (dark) ConcertHall else Manuscript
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
