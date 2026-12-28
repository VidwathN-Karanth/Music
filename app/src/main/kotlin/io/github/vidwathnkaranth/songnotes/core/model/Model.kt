package io.github.vidwathnkaranth.songnotes.core.model

import kotlin.math.roundToInt
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Newest file format this build understands. Anything newer opens read-only.
 * 2 added lyrics, video links, music links and what shows in setlists, 3 the song's own picture. An older app would drop them on its next save.
 * 4 added lyrics as one page that scrolls down. An older app would show only their beginning, so only songs that have them are written as 4.
 * 5 added writing on pages, for the same reason only in songs that have some.
 */
const val SCHEMA_VERSION = 5

/** What everything else is written as, so an older app can still change it. */
const val PLAIN_VERSION = 3

@OptIn(ExperimentalSerializationApi::class)
val FileJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    prettyPrintIndent = "  "
}

@Serializable
data class LibraryFile(
    val schemaVersion: Int = PLAIN_VERSION, val id: String,
    /** Ids of songs in the user's own order. A song that is not here comes after them, oldest first. */
    val order: List<String> = emptyList(),
)

/** The contents of `song.json`. The position in [pages] is the page order; nothing else decides it. */
@Serializable
data class SongFile(
    val schemaVersion: Int = PLAIN_VERSION,
    val id: String,
    val title: String,
    val tags: List<String> = emptyList(),
    val orientation: String = INHERIT,
    val timerSeconds: Int = 60,
    val added: Long = 0,
    val pages: List<Page> = emptyList(),
    val audio: List<AudioTrack> = emptyList(),
    val videos: List<Video> = emptyList(),
    /** Only for the library. Setlists and the stage never show them, so they have no tick. */
    val links: List<MusicLink> = emptyList(),
    /** Ids of pages that setlists leave out. Every new page shows until it is unticked. */
    val hidden: Set<String> = emptySet(),
    /** The user's own picture for the cover, a file in the song's folder. Null shows the drawn one. */
    val picture: String? = null,
) {
    /** The oldest format that can hold this song. */
    val needs get() = if (pages.any { it.written }) 5 else if (pages.any { it.scrolls }) 4 else PLAIN_VERSION
    companion object { const val INHERIT = "inherit" }
}

/** [pdfPage] counts from 0 inside a PDF, or inside lyrics too long for one page. Lyrics without it are one long page that scrolls down. */
@Serializable
data class Page(val id: String, val file: String, val pdfPage: Int? = null, val edit: Edit? = null) {
    val isLyrics get() = file.isLyrics()
    val scrolls get() = isLyrics && pdfPage == null
    val written get() = edit?.pen.orEmpty().isNotEmpty()
    fun with(pen: List<PenStroke>) = copy(edit = (edit ?: Edit()).copy(pen = pen).takeIf { !it.isNothing })
}

/** Names are written to `song.json` as they are, so never rename them. */
@Suppress("EnumEntryName")
@Serializable
enum class PenColor { black, red, blue, green }

/**
 * One line written on a page. [width] is a fraction of the longer side of the original picture.
 * [points] holds x and y in ten-thousandths of the original's width and height, each counted from the point before, which keeps the file small.
 * On lyrics that scroll down everything is counted in page widths, because their length can change.
 */
@Serializable
data class PenStroke(val color: PenColor, val width: Float, val points: String) {
    /** x, y, x, y and so on, as fractions of the page. Anything unreadable is left out. */
    fun xy(): FloatArray {
        val n = points.split(' ').mapNotNull { it.toIntOrNull() }
        val out = FloatArray(n.size / 2 * 2)
        var x = 0L; var y = 0L
        for (i in 0 until out.size step 2) { x += n[i]; y += n[i + 1]; out[i] = x / STEPS; out[i + 1] = y / STEPS }
        return out
    }

    companion object {
        private const val STEPS = 10_000f

        fun of(color: PenColor, width: Float, xy: List<Float>): PenStroke {
            var x = 0; var y = 0
            return PenStroke(color, width, xy.chunked(2).joinToString(" ") { (a, b) ->
                val nx = (a * STEPS).roundToInt(); val ny = (b * STEPS).roundToInt()
                "${nx - x} ${ny - y}".also { x = nx; y = ny }
            })
        }
    }
}

/**
 * Instructions for showing a page, never new pixels.
 *
 * [corners] are top-left, top-right, bottom-right, bottom-left as fractions of the original picture.
 * [black] and [white] are the points that become pure black and pure white.
 * [restore] holds brush strokes: brush radius followed by x, y pairs, all as fractions of the
 * original picture (the radius is a fraction of its longer side).
 * [pen] is what the user wrote on the page. It is drawn last, so cropping and cleaning never change it.
 */
@Serializable
data class Edit(
    val rotation: Float = 0f,
    val corners: List<List<Float>>? = null,
    val mode: CleanMode = CleanMode.original,
    val black: Float = mode.black,
    val white: Float = mode.white,
    val restore: List<List<Float>> = emptyList(),
    val pen: List<PenStroke> = emptyList(),
) {
    val isNothing get() = this == Edit()
    /** False when the numbers cannot belong to a page, as in a damaged file. */
    val isSound get() = (corners == null || corners.size == 4 && corners.all { it.size == 2 && it.all { n -> n in 0f..1f } }) && rotation in -3600f..3600f &&
        restore.all { it.size % 2 == 1 && it.all { n -> n in -100f..100f } } && pen.all { it.width in 0f..1f }
}

/** Names are written to `song.json` as they are, so never rename them. */
@Suppress("EnumEntryName")
@Serializable
enum class CleanMode(val black: Float, val white: Float) {
    original(0f, 1f),
    gentle(60 / 255f, 232 / 255f),
    clean(70 / 255f, 225 / 255f),
    bw(120 / 255f, 190 / 255f),
}

@Serializable
data class AudioTrack(
    val id: String,
    val file: String,
    val label: String,
    val added: Long = 0,
    val durationMs: Long = 0,
)

/** A YouTube link. The app never downloads or plays it, YouTube does. */
@Serializable
data class Video(val id: String, val url: String, val label: String, val added: Long = 0)

/** A song in Spotify, Apple Music or YouTube Music. [title] is empty until its card was loaded. [cover] is a file in the song's folder. */
@Serializable
data class MusicLink(val id: String, val url: String, val title: String = "", val artist: String = "", val cover: String? = null, val added: Long = 0)

/** What one setlist shows of one song: every page it knows in its own [order], and which of them it leaves out. */
@Serializable
data class Shows(val order: List<String> = emptyList(), val hidden: Set<String> = emptySet())

@Serializable
data class SetlistFile(
    val schemaVersion: Int = PLAIN_VERSION,
    val id: String,
    val title: String,
    val date: String? = null,
    val songs: List<String> = emptyList(),
    /** By song id. A song that is not here follows the ticks in the library. */
    val shows: Map<String, Shows> = emptyMap(),
)

/** A song together with where it lives. [folder] is its folder name inside `Songs`. */
@Serializable
data class Song(val folder: String, val data: SongFile, val readOnly: Boolean = false) {
    val id get() = data.id
    val title get() = data.title
    val pages get() = data.pages
    val audio get() = data.audio
    val videos get() = data.videos
    val links get() = data.links
    val path get() = "Songs/$folder"
}

/** [file] is the file name inside `Setlists`. */
@Serializable
data class Setlist(val file: String, val data: SetlistFile, val readOnly: Boolean = false) {
    val id get() = data.id
    val title get() = data.title
}

/** Lyrics that grew by a page: the new page belongs beside the part the setlist already knows. */
private fun Song.sibling(page: Page, known: Set<String>) = if (page.isLyrics) pages.lastOrNull { it.file == page.file && it.id in known }?.id else null

/** The song's pages in the order this setlist plays them, ticked or not. Pages added later come last. */
fun Song.pagesFor(shows: Shows?): List<Page> {
    if (shows == null) return pages
    val place = shows.order.withIndex().associate { it.value to it.index }
    return pages.sortedBy { place[it.id] ?: place[sibling(it, place.keys)] ?: Int.MAX_VALUE }
}

/** A part the setlist has never seen follows its tick in the library. */
fun Song.hiddenFor(shows: Shows?): Set<String> = if (shows == null) data.hidden else {
    val known = shows.order.toSet() + shows.hidden
    shows.hidden + data.hidden.filter { it !in known } + pages.filter { it.id !in known && sibling(it, known) in shows.hidden }.map { it.id }
}

/** The setlist's own copy, ready to be changed. */
fun Song.copyOf(shows: Shows?) = Shows(pagesFor(shows).map { it.id }, hiddenFor(shows))

/** The song as a setlist plays it: pages and lyrics only, never recordings or links. The library's own order and ticks are not touched. */
fun Song.shownWith(shows: Shows?): Song {
    val hidden = hiddenFor(shows)
    return copy(data = data.copy(pages = pagesFor(shows).filter { it.id !in hidden }, audio = emptyList(), videos = emptyList(), links = emptyList()))
}

/** The same song by name, whatever its capitals. */
fun Song.isCalled(title: String) = this.title.trim().equals(title.trim(), ignoreCase = true)

/** The song whose whole name is in one of these [files], such as “Vatapi” for “vatapi_class.m4a”. The longest name wins. */
fun List<Song>.namedIn(files: List<String>): Song? {
    fun words(text: String) = text.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }.joinToString(" ", " ", " ")
    val names = files.map { words(it.substringBeforeLast('.')) }
    return filter { it.title.any(Char::isLetterOrDigit) }.sortedByDescending { it.title.length }.find { song -> names.any { words(song.title) in it } }
}

/** [title], or “title (1)” and so on while a song with that name is already here. */
fun List<Song>.freeTitle(title: String): String = freeTitles(listOf(title))[0]

/** The same for songs that arrive together, which must not get the same name either. */
fun List<Song>.freeTitles(titles: List<String>): List<String> {
    fun plain(name: String) = name.trim().lowercase()
    val taken = mapTo(mutableSetOf()) { plain(it.title) }
    return titles.map { title -> (sequenceOf(title) + generateSequence(1) { it + 1 }.map { "$title ($it)" }).first { taken.add(plain(it)) } }
}

/** “Page 1”, “Lyrics”, “Page 2”: names follow the library order, so they mean the same page in every setlist. */
fun Song.pageNames(): Map<String, String> {
    var notes = 0; var lyrics = 0
    return pages.associate { it.id to if (it.isLyrics) { if (++lyrics == 1) "Lyrics" else "Lyrics $lyrics" } else "Page ${++notes}" }
}
