package io.github.vidwathnkaranth.songnotes.core.model

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.net.URLDecoder
import java.text.Normalizer
import java.util.Base64

const val LYRICS_LINES = 16
private const val LINE_LETTERS = 34

/** Lyrics are plain text files, so any computer can open them. */
fun String.isLyrics() = endsWith(".txt", ignoreCase = true)

private fun String.rows() = (length + LINE_LETTERS - 1).coerceAtLeast(LINE_LETTERS) / LINE_LETTERS

/** Splits lyrics into pages, between verses where it can. Always the same split for the same text. */
fun lyricPages(text: String): List<String> {
    val pages = mutableListOf<MutableList<String>>(mutableListOf())
    fun used() = pages.last().sumOf { it.rows() }
    text.replace("\r", "").trim().split(Regex("\n\\s*\n")).forEach { verse ->
        val lines = verse.lines().map { it.trim() }
        val rows = lines.sumOf { it.rows() }
        if (pages.last().isNotEmpty()) {
            if (used() + 1 + rows > LYRICS_LINES && rows <= LYRICS_LINES) pages += mutableListOf<String>() else pages.last() += ""
        }
        lines.forEach { line ->
            if (used() + line.rows() > LYRICS_LINES && pages.last().isNotEmpty()) pages += mutableListOf<String>()
            pages.last() += line
        }
    }
    return pages.map { it.joinToString("\n").trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
}

private val PART = Regex("(anu)?pallavi|(chitt?[ea] ?|citta ?|mukh?ta+yi ?)?s[wv]aram?s?|ch?arana(m|ms)?|a(va)?rohanam?|chorus|verse|bridge|refrain|intro|outro", RegexOption.IGNORE_CASE)

/** “Pallavi”, “Charanam 2:” and the like, which are drawn in red. */
fun isPartName(line: String) = PART.matches(line.trim().trimEnd(':', '.', '-', ' ', ']', ')').trimStart('[', '(').replace(Regex("[ .]*\\d+$"), ""))

private const val JUNK = "script,style,noscript,template,svg,iframe,form,button,select,nav,header,footer,aside,figure,[hidden],[aria-hidden=true]"
private const val BLOCKS = "address,article,blockquote,dd,div,dl,dt,h1,h2,h3,h4,h5,h6,li,main,ol,p,pre,section,table,td,th,tr,ul"
private val EXTRA = Regex(
    "\\b(share|print|tweet|whatsapp|facebook|instagram|telegram|subscribe|sign in|log ?in|comments?|advertisements?|cookies?|copyright|all rights|click here|read more|download|previous|next post|related|posted)\\b|©|https?:|www\\.",
    RegexOption.IGNORE_CASE,
)

private val MENU = setOf("home", "contact", "contact us", "about", "about us", "menu", "search", "help", "top", "back", "back to top", "faq", "sitemap", "links", "privacy policy")

/** Looks like part of the website and not of the song. Only a hint: the user decides. */
fun looksExtra(line: String) = line.length > 160 || EXTRA.containsMatchIn(line) || line.trim().lowercase() in MENU

/**
 * The part of a web page that looks most like a song: many short lines that are not links.
 * ponytail: a guess, never perfect. The user checks the text before it is saved.
 */
fun lyricsFrom(page: Document): String {
    hiddenNotation(page)?.let { return it }
    val body = page.body()
    body.select(JUNK).remove()
    val named = body.select("[data-lyrics-container],[class~=(?i)lyric],[id~=(?i)lyric]").filter { e -> e.parents().none { p -> named(p) } }
    val fromNames = named.joinToString("\n\n") { plain(it) }
    if (fromNames.lines().count { it.isNotBlank() } >= 4) return tidy(fromNames)
    // Lines count for the box they are in and half for the one around it, so the tightest box with most of the song wins.
    val score = HashMap<Element, Float>()
    body.select("*").filter { e -> e.children().none { it.`is`(BLOCKS) } && e.`is`("$BLOCKS,body") }.forEach { e ->
        val lines = plain(e).lines().count { it.isNotBlank() && it.length <= 90 }
        val linked = e.select("a").sumOf { it.text().length }.toFloat() / e.text().length.coerceAtLeast(1)
        val worth = lines * (1 - linked.coerceIn(0f, 1f))
        var box: Element? = e; var share = 1f
        repeat(3) { box?.let { score.merge(it, worth * share, Float::plus); box = it.parent() }; share *= .6f }
    }
    return tidy(plain(score.maxByOrNull { it.value }?.key ?: body))
}

/** Patantara draws its notation with a script, from text hidden in the page: URL-encoded, then base64. */
private fun hiddenNotation(page: Document): String? = page.selectFirst("script#notation[type=text/plain]")?.let { box ->
    runCatching { notationText(URLDecoder.decode(Base64.getMimeDecoder().decode(box.data()).decodeToString().replace("+", "%2B"), "UTF-8")) }.getOrNull()
}?.takeIf { it.isNotBlank() }

private val SETTING = Regex("([a-z][a-z ]*?) *= *(.*)", RegexOption.IGNORE_CASE)
private const val ROW_BEATS = 8

/**
 * Svaras with their words below. The tala pattern, such as “|| ,, ,, | ,, ||”, has one comma for each beat of a line,
 * so long lines can be broken at the bars and each part keeps its own words under it.
 */
internal fun notationText(raw: String): String {
    var bars = emptyList<Int>()
    val out = StringBuilder()
    fun clean(line: String) = line.trim().trimStart('#', '>', ' ').replace("*", "")
    raw.replace("\r", "").split(Regex("\n[ \t]*\n")).forEach { block ->
        val lines = block.lines().filter { line ->
            val setting = SETTING.matchEntire(line.trim())
            if (setting?.groupValues?.get(1) == "tala pattern") bars = setting.groupValues[2].split('|').map { bar -> bar.count { it == ',' } }.filter { it > 0 }
            line.isNotBlank() && setting == null
        }
        val beats = lines.map { it.trim().split(Regex("\\s+")) }
        // Remarks such as “> 1.” may stand above the svaras.
        val first = beats.indexOfFirst { bars.size > 1 && it.size == bars.sum() }
        val music = if (first >= 0) beats.drop(first) else emptyList()
        val fits = music.isNotEmpty() && music.all { it.size == bars.sum() }
        (if (fits) lines.take(first) else lines).forEach { out.append(clean(it)).append('\n') }
        if (fits) {
            var bar = 0; var at = 0
            while (bar < bars.size) {
                val row = mutableListOf(bars[bar++])
                while (bar < bars.size && row.sum() + bars[bar] <= ROW_BEATS) row += bars[bar++]
                music.forEachIndexed { i, line ->
                    var from = at
                    val parts = row.map { n -> line.subList(from, from + n).joinToString(" ").also { from += n } }
                    out.append(if (i > 0) parts.joinToString(" ") else parts.joinToString(" | ") + if (bar < bars.size) " |" else " ||").append('\n')
                }
                at += row.sum()
            }
        }
        // A heading stays with what follows it.
        if (lines.isNotEmpty() && !(lines.size == 1 && lines[0].startsWith("##"))) out.append('\n')
    }
    // One sign per letter, because fonts draw a loose accent badly.
    return tidy(Normalizer.normalize(out, Normalizer.Form.NFC))
}

private fun named(e: Element) = e.hasAttr("data-lyrics-container") || "lyric" in e.className().lowercase() || "lyric" in e.id().lowercase()

private fun plain(root: Element): String = buildString {
    /** Ends the line, or leaves one empty line, without adding to breaks that are already there. */
    fun breaks(wanted: Int) { if (isNotBlank()) repeat(wanted - takeLastWhile { it.isWhitespace() }.count { it == '\n' }) { append('\n') } }
    fun walk(e: Element) {
        val keep = e.normalName() == "pre"
        for (node in e.childNodes()) when (node) {
            is TextNode -> append(if (keep) node.wholeText else node.wholeText.replace(Regex("\\s+"), " "))
            is Element -> {
                val name = node.normalName()
                val block = node.`is`(BLOCKS)
                if (name == "br") append('\n') else {
                    if (block) breaks(1)
                    walk(node)
                    if (block) breaks(if (name == "p" || name.length == 2 && name[0] == 'h') 2 else 1)
                }
            }
        }
    }
    walk(root)
}

private fun tidy(text: String) = text.lines().joinToString("\n") { it.replace('\u00a0', ' ').replace(Regex("[\\u200b\\ufeff]"), "").trim() }.replace(Regex("\n{3,}"), "\n\n").trim()

private val YOUTUBE = Regex("(www\\.|m\\.)?(youtube\\.com|youtu\\.be)")

/** The link as YouTube should open it, or null when it leads anywhere else. YouTube Music has its own place, see [musicLink]. */
fun youtubeLink(typed: String): String? = webLink(typed)?.takeIf { YOUTUBE.matches(java.net.URI(it).host.lowercase()) }

/** Adds https:// where it is missing. Null when it is not a web address. */
fun webLink(typed: String): String? {
    val text = Regex("\\S+\\.\\S+").find(typed.trim())?.value ?: return null
    val full = when {
        text.startsWith("https://", true) -> text
        text.startsWith("http://", true) -> "https://" + text.substring(7)
        "://" in text -> return null
        else -> "https://$text"
    }
    return runCatching { java.net.URI(full) }.getOrNull()?.takeIf { it.host != null && '.' in it.host }?.let { full }
}
