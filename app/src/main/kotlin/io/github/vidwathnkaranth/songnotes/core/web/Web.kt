package io.github.vidwathnkaranth.songnotes.core.web

import io.github.vidwathnkaranth.songnotes.core.model.MusicCard
import io.github.vidwathnkaranth.songnotes.core.model.MusicService
import io.github.vidwathnkaranth.songnotes.core.model.lyricsFrom
import io.github.vidwathnkaranth.songnotes.core.model.musicCard
import io.github.vidwathnkaranth.songnotes.core.model.webLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

// The only file in the app that uses the internet: for lyrics from a website and for the cards of music links.

private const val MOST_BYTES = 3_000_000
private const val MOST_LETTERS = 20_000

private class Answer(val type: String, val bytes: ByteArray)

/** Failures carry a sentence for the user. */
private fun get(link: String, accept: String): Answer {
    val web = URL(link).openConnection() as HttpURLConnection
    try {
        web.connectTimeout = 15_000
        web.readTimeout = 15_000
        // Android's own name for itself would tell the website the exact phone model.
        web.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile)")
        web.setRequestProperty("Accept", accept)
        val code = web.responseCode
        if (code == 404 || code == 410) throw IOException("There is no page at this address.")
        if (code !in 200..299) throw IOException("This website doesn’t let apps read it. Copy the lyrics in your browser and paste them here.")
        val bytes = web.inputStream.use { input ->
            val all = ByteArrayOutputStream()
            val part = ByteArray(16_384)
            while (all.size() < MOST_BYTES) { val n = input.read(part); if (n < 0) break; all.write(part, 0, n) }
            all.toByteArray()
        }
        return Answer(web.contentType.orEmpty().lowercase(), bytes)
    } catch (e: UnknownHostException) {
        throw IOException("The website can’t be reached. Check the address and your internet connection.", e)
    } catch (e: java.net.SocketTimeoutException) {
        throw IOException("The website took too long to answer. Try again.", e)
    } finally {
        web.disconnect()
    }
}

suspend fun fetchLyrics(address: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val link = webLink(address) ?: throw IOException("That doesn’t look like a web address.")
        val answer = get(link, "text/html,text/plain")
        val type = answer.type
        if (type.isNotEmpty() && !type.startsWith("text/") && "html" !in type) throw IOException("This address is a file, not a web page.")
        val letters = Regex("charset=[\"']?([\\w-]+)").find(type)?.groupValues?.get(1)?.takeIf { runCatching { charset(it) }.isSuccess }
        val text = if (type.startsWith("text/plain")) answer.bytes.toString(charset(letters ?: "UTF-8")) else lyricsFrom(Jsoup.parse(answer.bytes.inputStream(), letters, link))
        text.trim().take(MOST_LETTERS).ifEmpty { throw IOException("No text was found on this page. Copy the lyrics in your browser and paste them here.") }
    }
}

/** Title, artist and cover picture of a music link. Null without internet, or when the service does not say. */
suspend fun fetchCard(link: String): Pair<MusicCard, ByteArray?>? = withContext(Dispatchers.IO) {
    runCatching {
        val card = if (MusicService.of(link) == MusicService.YouTubeMusic) {
            musicCard(get("https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode(link, "UTF-8"), "application/json").bytes.decodeToString())
        } else musicCard(Jsoup.parse(get(link, "text/html").bytes.inputStream(), null, link))
        card?.let { it to it.picture?.let { at -> runCatching { get(at, "image/jpeg,image/png").takeIf { a -> a.type.startsWith("image/") }?.bytes }.getOrNull() } }
    }.getOrNull()
}
