package io.github.vidwathnkaranth.songnotes.core.model

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.nodes.Document
import java.net.URI

/** The music apps a song can link to. The app never plays or downloads their music, it only opens the link. */
enum class MusicService(val label: String, private val hosts: Regex) {
    Spotify("Spotify", Regex("(open|play)\\.spotify\\.com|spotify\\.link|spotify\\.app\\.link")),
    AppleMusic("Apple Music", Regex("(geo\\.)?(music|itunes)\\.apple\\.com")),
    YouTubeMusic("YouTube Music", Regex("music\\.youtube\\.com"));

    companion object {
        fun of(url: String): MusicService? = runCatching { URI(url).host.lowercase() }.getOrNull()?.let { host -> entries.find { it.hosts.matches(host) } }
    }
}

/** The link as its music app should open it, or null when it leads anywhere else. */
fun musicLink(typed: String): String? = webLink(typed)?.takeIf { MusicService.of(it) != null }

/** What a music service says about a link. [picture] is a web address. */
data class MusicCard(val title: String, val artist: String, val picture: String?)

/** Spotify and Apple Music describe a song in the head of its web page. */
fun musicCard(page: Document): MusicCard? {
    fun meta(name: String) = page.selectFirst("meta[property=$name], meta[name=$name]")?.attr("content")?.replace('\u00a0', ' ')?.trim().orEmpty()
    val named = meta("og:title")
    val about = meta("og:description").split(" · ")
    val apple = meta("apple:title")
    val title = apple.ifEmpty { Regex("Listen to (.+) - \\S+ by .+ \\| Spotify").matchEntire(named)?.groupValues?.get(1) ?: named }
    if (title.isEmpty()) return null
    val artist = if (apple.isEmpty()) about[0].takeIf { about.size > 2 }.orEmpty()
    else named.removePrefix(apple).removeSuffix(" on Apple Music").takeIf { it.startsWith(" by ") }?.removePrefix(" by ").orEmpty()
    // Apple offers a wide banner with empty sides; the same address also gives the square cover.
    val picture = meta("og:image").replace(Regex("/\\d+x\\d+[a-z]+(-\\d+)?\\.(jpg|png)$"), "/400x400cc.jpg")
    return MusicCard(title, artist, webLink(picture))
}

/** YouTube answers with JSON instead. */
fun musicCard(json: String): MusicCard? = runCatching {
    val all = FileJson.parseToJsonElement(json).jsonObject
    fun text(name: String) = all[name]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    // This size has no black bars above and below.
    MusicCard(text("title"), text("author_name").removeSuffix(" - Topic"), webLink(text("thumbnail_url").replace("/hqdefault.", "/mqdefault."))).takeIf { it.title.isNotEmpty() }
}.getOrNull()
