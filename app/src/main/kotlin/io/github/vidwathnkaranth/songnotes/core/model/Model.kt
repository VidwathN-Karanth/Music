package io.github.vidwathnkaranth.songnotes.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Newest file format this build understands. Anything newer opens read-only.
 * 2 added lyrics, video links, music links and what shows in setlists, 3 the song's own picture. An older app would drop them on its next save.
 */
const val SCHEMA_VERSION = 3

@OptIn(ExperimentalSerializationApi::class)
val FileJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    prettyPrintIndent = "  "
}

@Serializable
data class LibraryFile(val schemaVersion: Int = SCHEMA_VERSION, val id: String)

/** The contents of `song.json`. The position in [pages] is the page order; nothing else decides it. */
@Serializable
data class SongFile(
    val schemaVersion: Int = SCHEMA_VERSION,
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
    companion object { const val INHERIT = "inherit" }
}

/** [pdfPage] counts from 0 inside a PDF, or inside lyrics too long for one page. */
@Serializable
data class Page(val id: String, val file: String, val pdfPage: Int? = null, val edit: Edit? = null) {
    val isLyrics get() = file.isLyrics()
}

/**
 * Instructions for showing a page, never new pixels.
 *
 * [corners] are top-left, top-right, bottom-right, bottom-left as fractions of the original picture.
 * [black] and [white] are the points that become pure black and pure white.
 * [restore] holds brush strokes: brush radius followed by x, y pairs, all as fractions of the
 * original picture (the radius is a fraction of its longer side).
 */
@Serializable
data class Edit(
    val rotation: Float = 0f,
    val corners: List<List<Float>>? = null,
    val mode: CleanMode = CleanMode.original,
    val black: Float = mode.black,
    val white: Float = mode.white,
    val restore: List<List<Float>> = emptyList(),
) {
    val isNothing get() = this == Edit()
    /** False when the numbers cannot belong to a page, as in a damaged file. */
    val isSound get() = (corners == null || corners.size == 4 && corners.all { it.size == 2 && it.all { n -> n in 0f..1f } }) && rotation in -3600f..3600f &&
        restore.all { it.size % 2 == 1 && it.all { n -> n in -100f..100f } }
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
    val schemaVersion: Int = SCHEMA_VERSION,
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

/** “Page 1”, “Lyrics”, “Page 2”: names follow the library order, so they mean the same page in every setlist. */
fun Song.pageNames(): Map<String, String> {
    var notes = 0; var lyrics = 0
    return pages.associate { it.id to if (it.isLyrics) { if (++lyrics == 1) "Lyrics" else "Lyrics $lyrics" } else "Page ${++notes}" }
}
