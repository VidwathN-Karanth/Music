package io.github.vidwathnkaranth.songnotes.core.web

import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import io.github.vidwathnkaranth.songnotes.core.model.MusicCard
import io.github.vidwathnkaranth.songnotes.core.model.MusicService
import io.github.vidwathnkaranth.songnotes.core.model.lyricsFrom
import io.github.vidwathnkaranth.songnotes.core.model.musicCard
import io.github.vidwathnkaranth.songnotes.core.model.webLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.security.DigestInputStream
import java.security.MessageDigest

// The only file in the app that uses the internet: for lyrics from a website, for the cards of music links,
// and to look for a newer version of the app and fetch it.

private const val MOST_BYTES = 3_000_000
private const val MOST_LETTERS = 20_000
private const val MOST_APP = 200_000_000L
private const val HOME = "VidwathN-Karanth/Music"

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

/** The app file of a release. [digest] is its fingerprint, “sha256:…”. */
@Serializable
data class AppFile(val name: String, @SerialName("browser_download_url") val link: String, val digest: String? = null)

@Serializable
data class Release(@SerialName("tag_name") val tag: String, val assets: List<AppFile> = emptyList())

/** Compares number by number, so 1.0.10 is newer than 1.0.9. */
fun isNewer(tag: String, installed: String): Boolean {
    fun numbers(name: String) = Regex("\\d+").findAll(name).map { it.value.toInt() }.toList()
    val new = numbers(tag); val old = numbers(installed)
    val at = (0 until maxOf(new.size, old.size)).firstOrNull { new.getOrElse(it) { 0 } != old.getOrElse(it) { 0 } } ?: return false
    return new.getOrElse(at) { 0 } > old.getOrElse(at) { 0 }
}

/** The app file of a newer release on GitHub. Null when there is none, and also without internet. */
suspend fun findUpdate(installed: String): AppFile? = withContext(Dispatchers.IO) {
    runCatching {
        val latest = FileJson.decodeFromString(Release.serializer(), get("https://api.github.com/repos/$HOME/releases/latest", "application/vnd.github+json").bytes.decodeToString())
        latest.assets.firstOrNull { it.name.endsWith(".apk") && it.link.startsWith("https://github.com/$HOME/releases/download/") }?.takeIf { isNewer(latest.tag, installed) }
    }.getOrNull()
}

/** Puts the update into [file], unless it is already there. A broken download never stays. Android itself refuses an app that is not signed with the same key. */
suspend fun fetchUpdate(update: AppFile, file: File, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
    val print = MessageDigest.getInstance("SHA-256")
    fun read(input: java.io.InputStream, onPart: (ByteArray, Int) -> Unit): Boolean {
        print.reset()
        DigestInputStream(input, print).use { val part = ByteArray(65_536); while (true) { val n = it.read(part); if (n < 0) break; onPart(part, n) } }
        return update.digest == "sha256:" + print.digest().joinToString("") { "%02x".format(it) }
    }
    if (file.exists() && read(file.inputStream()) { _, _ -> }) return@withContext
    val web = URL(update.link).openConnection() as HttpURLConnection
    try {
        web.connectTimeout = 15_000
        web.readTimeout = 15_000
        web.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile)")
        if (web.responseCode != 200) throw IOException("The update can’t be downloaded")
        val size = web.contentLengthLong
        var got = 0L
        file.parentFile?.mkdirs()
        val whole = file.outputStream().use { out ->
            read(web.inputStream) { part, n ->
                ensureActive()
                got += n
                if (got > MOST_APP) throw IOException("The update is too big")
                out.write(part, 0, n)
                if (size > 0) progress(got / size.toFloat())
            }
        }
        if (!whole) throw IOException("The download is not complete")
    } catch (e: Throwable) {
        file.delete()
        throw e
    } finally {
        web.disconnect()
    }
}
