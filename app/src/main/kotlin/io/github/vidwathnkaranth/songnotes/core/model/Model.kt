package io.github.vidwathnkaranth.songnotes.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Newest file format this build understands. Anything newer opens read-only. */
const val SCHEMA_VERSION = 1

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
) {
    companion object { const val INHERIT = "inherit" }
}

@Serializable
data class Page(val id: String, val file: String, val pdfPage: Int? = null, val edit: Edit? = null)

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

@Serializable
data class SetlistFile(
    val schemaVersion: Int = SCHEMA_VERSION,
    val id: String,
    val title: String,
    val date: String? = null,
    val songs: List<String> = emptyList(),
)

/** A song together with where it lives. [folder] is its folder name inside `Songs`. */
@Serializable
data class Song(val folder: String, val data: SongFile, val readOnly: Boolean = false) {
    val id get() = data.id
    val title get() = data.title
    val pages get() = data.pages
    val audio get() = data.audio
    val path get() = "Songs/$folder"
}

/** [file] is the file name inside `Setlists`. */
@Serializable
data class Setlist(val file: String, val data: SetlistFile, val readOnly: Boolean = false) {
    val id get() = data.id
    val title get() = data.title
}
