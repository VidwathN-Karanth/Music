package io.github.vidwathnkaranth.songnotes.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The icons drawn in the approved screens, as the same 24-unit line paths. */
object Icons {
    private fun line(path: String, width: Float = 1.8f) = ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ).build()

    private fun solid(path: String) = ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()

    private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    val Settings = line("M4 7h9M19 7h1M4 17h1M11 17h9" + circle(16f, 7f, 2.6f) + circle(8f, 17f, 2.6f), 1.7f)
    val Search = line(circle(11f, 11f, 6.5f) + "M16 16l4 4")
    val Down = line("M6 9l6 6 6-6", 2f)
    val Add = line("M12 5v14M5 12h14", 2.2f)
    val Library = line("M8 4h11v13H8zM5 7v13h11")
    val Setlists = line("M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01")
    val Back = line("M15 5l-7 7 7 7")
    val Next = line("M9 5l7 7-7 7", 2.4f)
    val Previous = line("M15 5l-7 7 7 7", 2.4f)
    val More = line("M12 5.5h.01M12 12h.01M12 18.5h.01", 2.6f)
    val Handle = line("M5 9h14M5 15h14")
    val Moon = line("M19 14.5A7.5 7.5 0 0 1 9.5 5 7.5 7.5 0 1 0 19 14.5z")
    val Sun = line(circle(12f, 12f, 4f) + "M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4-1.4")
    val Pause = solid("M7 5h4v14H7zM13 5h4v14h-4z")
    val Play = solid("M8 5l11 7-11 7z")
    val Lock = line("M5 11h14v9H5zM8 11V8a4 4 0 0 1 8 0v3")
    val Pdf = line("M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6")
    val Turning = line("M5 4h9l5 5v11H5zM14 4v5h5")
    val Share = line("M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0M8.6 10.5l6.8-4M8.6 13.5l6.8 4")
    val Rotation = line("M4 12a8 8 0 0 1 14-5.3M20 12a8 8 0 0 1-14 5.3M18 3v4h-4M6 21v-4h4")
    val Edit = line("M5 19l1-4L16 5l3 3L9 18z")
    val HideFromSetlists = line("M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01M4 21L20 3")
    val Close = line("M6 6l12 12M18 6L6 18")
    val Link = line("M10 14a4 4 0 0 0 6 .4l3-3a4 4 0 0 0-5.700-5.700l-1 1M14 10a4 4 0 0 0-6-.4l-3 3a4 4 0 0 0 5.700 5.700l1-1")
    val Mic = line("M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21")
    val Photos = line("M4 6h16v13H4zM4 16l5-5 4 4 2.500-2.500L20 17" + circle(15.5f, 9.5f, 1.2f))
    val Scan = line("M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4M4 12h16")
    val Bell = line("M6 16V11a6 6 0 0 1 12 0v5l1.500 2h-15zM10 21h4")
    val Check = line("M5 12.5l4.5 4.5L19 7.5", 2.2f)
    val Undo = line("M9 7L4.5 11.5 9 16M5 11.5h9a5 5 0 0 1 0 10h-3")
    val Redo = line("M15 7l4.5 4.5L15 16M19 11.5h-9a5 5 0 0 0 0 10h3")
    val Eraser = line("M4 15l9.5-9.5 6 6L12 19H8zM9 10l6 6M12 19h8")
    val Trash = line("M5 7h14M9 7V4h6v3M7 7l1 13h8l1-13")
    val Note = line("M9 17.500V6l10.500-2v11.500" + circle(6.5f, 17.5f, 2.5f) + circle(17f, 15.5f, 2.5f))
    val NextTrack = solid("M5.500 5l10 7-10 7zM16.500 5h2.500v14h-2.500z")
    val PreviousTrack = solid("M18.500 5l-10 7 10 7zM5 5h2.500v14H5z")
    private const val TEN = "M9.300 11.200l1.200-.9v5.200M12.600 12.900a1.350 2.600 0 1 0 2.700 0a1.350 2.600 0 1 0-2.700 0"
    val Forward10 = line("M20 13a8 8 0 1 1-8-8h2M11.500 2l3 3-3 3$TEN", 1.5f)
    val Back10 = line("M4 13a8 8 0 1 0 8-8h-2M12.500 2l-3 3 3 3$TEN", 1.5f)
    val Shuffle = line("M4 7h3.500l8 10H20M4 17h3.500l2.200-2.700M13.300 9.700L15.500 7H20M17.500 4.500L20 7l-2.500 2.500M17.500 14.500L20 17l-2.500 2.500")
    private const val LOOP = "M5 11V9a2 2 0 0 1 2-2h12M16 4l3 3-3 3M19 13v2a2 2 0 0 1-2 2H5M8 14l-3 3 3 3"
    val Repeat = line(LOOP)
    val RepeatOne = line(LOOP + "M11.300 10.800l1.200-.9v4.200")
    val Queue = line("M4 6h16M4 11h16M4 16h7M15 14l5.500 3.200-5.500 3.200z")
    val Gear = line("M10.2 5.3L10.4 2.7L13.6 2.7L13.8 5.3L15.5 6.0L17.4 4.3L19.7 6.6L18.0 8.6L18.7 10.2L21.3 10.4L21.3 13.6L18.7 13.8L18.0 15.4L19.7 17.4L17.4 19.7L15.5 18.0L13.8 18.7L13.6 21.3L10.4 21.3L10.2 18.7L8.6 18.0L6.6 19.7L4.3 17.4L6.0 15.4L5.3 13.8L2.7 13.6L2.7 10.4L5.3 10.2L6.0 8.5L4.3 6.6L6.6 4.3L8.5 6.0zM12 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6z")
}
