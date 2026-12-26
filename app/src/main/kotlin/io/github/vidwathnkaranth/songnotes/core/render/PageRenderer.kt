package io.github.vidwathnkaranth.songnotes.core.render

import io.github.vidwathnkaranth.songnotes.core.model.PenStroke
import io.github.vidwathnkaranth.songnotes.core.model.lyricPages
import io.github.vidwathnkaranth.songnotes.core.model.isPartName
import io.github.vidwathnkaranth.songnotes.core.model.isLyrics
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.R
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.graphics.toArgb
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableStringBuilder
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Turns a page (a photo or one page of a PDF, plus its edits) into a picture of the right size.
 * Everything here runs off the main thread.
 */
class PageRenderer(private val context: Context) {
    private val heavy = Dispatchers.Default.limitedParallelism(3)
    private val cacheDir get() = File(context.cacheDir, "pages").apply { mkdirs() }

    /** About 60 library pictures, counted in kilobytes. */
    private val thumbs = object : LruCache<String, Bitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount / 1024
    }

    // Android allows one open page per PDF and is not thread-safe, so every use goes through one lock.
    private val pdfLock = Mutex()
    private val pdfs = LinkedHashMap<Uri, PdfRenderer>()

    private fun pdf(uri: Uri): PdfRenderer = pdfs[uri] ?: run {
        if (pdfs.size >= 2) pdfs.keys.first().let { pdfs.remove(it)?.close() }
        val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: throw FileNotFoundException(uri.toString())
        try { PdfRenderer(fd) } catch (e: Throwable) { fd.close(); throw e }.also { pdfs[uri] = it }
    }

    suspend fun pageCount(uri: Uri): Int = withContext(Dispatchers.IO) { pdfLock.withLock { pdf(uri).pageCount } }

    /** After files may have changed outside the app. */
    suspend fun forget() = withContext(Dispatchers.IO) {
        pdfLock.withLock { pdfs.values.forEach { it.close() }; pdfs.clear() }
        thumbs.evictAll()
        cacheDir.deleteRecursively()
        Unit
    }

    fun trimCache() {
        val files = cacheDir.listFiles().orEmpty().sortedByDescending { it.lastModified() }
        var total = 0L
        files.forEach { total += it.length(); if (total > 250L * 1024 * 1024) it.delete() }
    }

    /** The untouched original, at most [side] pixels on its longer side. */
    suspend fun original(uri: Uri, pdfPage: Int?, side: Int): Bitmap = withContext(Dispatchers.IO) {
        if (uri.isLyrics()) lyrics(uri, pdfPage ?: 0, side)
        else if (pdfPage != null) pdfLock.withLock {
            pdf(uri).openPage(pdfPage).use { page ->
                val k = side.toFloat() / max(page.width, page.height)
                val bitmap = Bitmap.createBitmap(max(1, (page.width * k).toInt()), max(1, (page.height * k).toInt()), Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        } else {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val k = side.toFloat() / max(info.size.width, info.size.height)
                if (k < 1) decoder.setTargetSize(max(1, (info.size.width * k).toInt()), max(1, (info.size.height * k).toInt()))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
    }

    /**
     * The page as it should look on screen, fitting inside [maxW] by [maxH].
     * A page that cannot be shown becomes a sheet saying why, so one bad file never stops a concert.
     */
    suspend fun page(uri: Uri, pdfPage: Int?, edit: Edit?, maxW: Int, maxH: Int): Bitmap = withContext(heavy) {
        try {
            render(uri, pdfPage, edit ?: Edit(), maxW, maxH)
        } catch (_: FileNotFoundException) {
            note("This page’s file is missing from the library folder.", maxW, maxH)
        } catch (_: SecurityException) {
            note("This page’s file is missing, or the PDF has a password.", maxW, maxH)
        } catch (_: IOException) {
            note("This page’s file is damaged and cannot be opened.", maxW, maxH)
        } catch (_: IllegalArgumentException) {
            note("This page is no longer in the file.", maxW, maxH)
        } catch (_: OutOfMemoryError) {
            note("This page is too large for this device.", maxW, maxH)
        }.onScreen()
    }

    /** The page for a PDF: about 200 dots per inch on A4 paper. Problems are thrown, not drawn. */
    suspend fun print(uri: Uri, pdfPage: Int?, edit: Edit?): Bitmap = withContext(heavy) { render(uri, pdfPage, edit ?: Edit(), 1654, 2339) }

    /** Lyrics as one page of any length, for a screen of [w] by [h]. Kept as text, so it is sharp at every zoom. */
    suspend fun long(uri: Uri, w: Int, h: Int, pen: List<PenStroke> = emptyList(), fixed: Boolean = pen.isNotEmpty()): LongPage = withContext(heavy) {
        val text = try { read(uri) } catch (_: IOException) { "This page’s file is missing from the library folder." }
        long(text, w, h, pen, fixed)
    }

    /** With writing, or when [fixed], lines break at the same words on every screen, so the writing stays where it belongs. */
    private fun long(text: String, w: Int, h: Int, pen: List<PenStroke>, fixed: Boolean): LongPage {
        val k = (if (fixed) w else min(w, h)) / LongPage.WIDTH
        val clean = text.replace("\r", "").trim().lines().joinToString("\n") { it.trim() }
        return LongPage(set(coloured(clean), ink(50f), max(1, (w / k - 2 * LongPage.SIDE).toInt())), Ink(pen, LongPage.WIDTH, LongPage.WIDTH), k)
    }

    /** Lyrics with writing, for a PDF: the long page cut into sheets between two lines. [sheet] gets them one at a time. */
    suspend fun printLong(uri: Uri, pen: List<PenStroke>, sheet: suspend (Bitmap) -> Unit) = withContext(heavy) {
        val w = 1654; val h = 2339; val margin = 90f
        val page = long(read(uri), w, h, pen, true)
        var from = 0f
        while (from < page.end) {
            val top = if (from == 0f) 0f else margin
            val room = from + h / page.k - top - margin
            val line = page.lineTop(room)
            val to = if (room >= page.end || line <= from) room else line
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.eraseColor(Stage.lyricPaper.toArgb())
            Canvas(out).run { clipRect(0f, top * page.k, w.toFloat(), (top + to - from) * page.k); translate(0f, (top - from) * page.k); page.draw(this) }
            sheet(out)
            from = to
        }
    }

    suspend fun thumb(uri: Uri, pdfPage: Int?, edit: Edit?, width: Int): Bitmap {
        val key = "$uri|$pdfPage|${edit.hashCode()}|$width"
        return thumbs[key] ?: page(uri, pdfPage, edit, width, width * 2).also { thumbs.put(key, it) }
    }

    fun cachedThumb(uri: Uri, pdfPage: Int?, edit: Edit?, width: Int): Bitmap? = thumbs["$uri|$pdfPage|${edit.hashCode()}|$width"]

    private suspend fun render(uri: Uri, pdfPage: Int?, edit: Edit, maxW: Int, maxH: Int): Bitmap {
        if (uri.isLyrics() && pdfPage == null) {
            // The beginning of a long page, for its card.
            val h = min(maxH, (maxW * PAPER).toInt()); val w = max(1, (h / PAPER).toInt())
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(Stage.lyricPaper.toArgb()); long(uri, w, h, edit.pen).draw(Canvas(it)) }
        }
        if (edit.pen.isEmpty()) return bare(uri, pdfPage, edit, maxW, maxH)
        val bare = edit.copy(pen = emptyList())
        val page = bare(uri, pdfPage, bare, maxW, maxH)
        val out = if (page.isMutable) page else page.copy(Bitmap.Config.ARGB_8888, true)
        val (w, h) = sizeOf(uri, pdfPage)
        Canvas(out).run { setMatrix(Geometry(w, h, bare, out.width, out.height).matrix); Ink(edit.pen, w.toFloat(), h.toFloat()).draw(this) }
        return out
    }

    /** The page with its edits, but without the writing. */
    private suspend fun bare(uri: Uri, pdfPage: Int?, edit: Edit, maxW: Int, maxH: Int): Bitmap {
        if (uri.isLyrics()) return original(uri, pdfPage, min(maxH, (maxW * PAPER).toInt()))
        if (edit.isNothing) {
            // A page is limited by width or height, never both, so ask for the exact longer side.
            val side = fitSide(uri, pdfPage, maxW, maxH)
            return original(uri, pdfPage, side)
        }
        val file = File(cacheDir, key("$uri|$pdfPage|$maxW|$maxH|" + FileJson.encodeToString(Edit.serializer(), edit)) + ".jpg")
        val cleaning = edit.mode != CleanMode.original
        if (cleaning && file.exists()) {
            BitmapFactory.decodeFile(file.path)?.let { file.setLastModified(System.currentTimeMillis()); return it }
        }
        // Cleaning needs enough pixels to tell a dot from dust, even for a small picture.
        val grow = if (cleaning) max(1f, 1400f / max(maxW, maxH)) else 1f
        val w = (maxW * grow).toInt(); val h = (maxH * grow).toInt()
        val source = original(uri, pdfPage, min(MAX_SIDE, (max(w, h) / cropShare(edit)).toInt()))
        currentCoroutineContext().ensureActive()
        var result = develop(warp(source, edit, w, h), edit) { strokes(source, edit, w, h) }
        if (grow > 1f) result = result.shrink(maxW, maxH)
        if (cleaning) runCatching {
            val part = File(file.path + ".part")
            part.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 93, it) }
            part.renameTo(file)
        }
        return result
    }

    private suspend fun fitSide(uri: Uri, pdfPage: Int?, maxW: Int, maxH: Int): Int {
        val (w, h) = sizeOf(uri, pdfPage)
        val k = min(maxW / w.toFloat(), maxH / h.toFloat())
        return max(1, (max(w, h) * k).roundToInt())
    }

    /** Width and height of the original. Only their relation counts for a PDF and for lyrics. */
    suspend fun sizeOf(uri: Uri, pdfPage: Int?): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (uri.isLyrics()) 1000 to (1000 * PAPER).toInt()
        else if (pdfPage != null) pdfLock.withLock { pdf(uri).openPage(pdfPage).use { it.width to it.height } }
        else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            var turned = false
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                ?: Unit
            context.contentResolver.openInputStream(uri)?.use {
                turned = runCatching { android.media.ExifInterface(it).getAttributeInt("Orientation", 1) in 5..8 }.getOrDefault(false)
            }
            if (bounds.outWidth <= 0) throw IOException("Not a picture")
            if (turned) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
        }
    }

    // ---- edits ----

    /** Crops, straightens and turns [source]. */
    fun warp(source: Bitmap, edit: Edit, maxW: Int, maxH: Int): Bitmap {
        val g = Geometry(source.width, source.height, edit, maxW, maxH)
        val out = Bitmap.createBitmap(g.width, g.height, Bitmap.Config.ARGB_8888)
        out.eraseColor(Color.WHITE)
        Canvas(out).drawBitmap(source, g.matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** The restore brush, drawn in the same place as the warped page. */
    fun strokes(source: Bitmap, edit: Edit, maxW: Int, maxH: Int): ByteArray? {
        if (edit.restore.isEmpty()) return null
        val g = Geometry(source.width, source.height, edit, maxW, maxH)
        val map = Bitmap.createBitmap(g.width, g.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(map).apply { setMatrix(g.matrix) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.WHITE
        }
        for (stroke in edit.restore) {
            if (stroke.size < 3) continue
            paint.strokeWidth = stroke[0] * 2 * max(source.width, source.height)
            val path = Path()
            for (i in 1 until stroke.size - 1 step 2) {
                val x = stroke[i] * source.width; val y = stroke[i + 1] * source.height
                if (i == 1) { path.moveTo(x, y); path.lineTo(x + .1f, y) } else path.lineTo(x, y)
            }
            canvas.drawPath(path, paint)
        }
        val px = map.pixels()
        return ByteArray(px.size) { (px[it] ushr 24).toByte() }
    }

    private fun develop(page: Bitmap, edit: Edit, restore: () -> ByteArray?): Bitmap {
        val px = page.pixels()
        val done = if (edit.mode == CleanMode.original) {
            if (edit.black <= 0f && edit.white >= 1f) return page
            px.also { applyLevels(it, edit.black, edit.white) }
        } else {
            val flat = flatten(page.width, page.height, px)
            val mask = if (edit.mode == CleanMode.gentle) null else inkMask(flat)
            finish(flat, edit.mode, edit.black, edit.white, mask, restore())
        }
        page.setPixels(done, 0, page.width, 0, 0, page.width, page.height)
        return page
    }

    private val serif by lazy { ResourcesCompat.getFont(context, R.font.playfair) }
    private fun Uri.isLyrics() = lastPathSegment?.isLyrics() == true

    /** One page of saved lyrics, set like a printed song sheet, [h] pixels high. */
    private fun lyrics(uri: Uri, part: Int, h: Int): Bitmap {
        val pages = lyricPages(read(uri))
        val shown = coloured(pages[part.coerceIn(pages.indices)])
        val w = max(1, (h / PAPER).toInt())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.eraseColor(Stage.lyricPaper.toArgb())
        val paint = ink(w * .05f)
        fun set() = set(shown, paint, max(1, (w * .84f).toInt()))
        var layout = set()
        // Some scripts are wider or taller than the split counts on, so the letters shrink until everything is on the page.
        while (layout.height > h * .88f && paint.textSize > w * .015f) { paint.textSize *= .94f; layout = set() }
        Canvas(out).run { translate(w * .08f, h * .06f); layout.draw(this) }
        return out
    }

    private fun read(uri: Uri) = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: throw FileNotFoundException(uri.toString())

    /** Part names in red. */
    private fun coloured(text: String) = SpannableStringBuilder(text).apply {
        var at = 0
        text.lines().forEach { line ->
            if (isPartName(line)) setSpan(ForegroundColorSpan(Stage.redPen.toArgb()), at, at + line.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            at += line.length + 1
        }
    }

    /** Linear: letters keep their relation at every size, so a card breaks its lines like the full page. */
    private fun ink(size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply { color = Stage.lyricInk.toArgb(); typeface = serif; fontVariationSettings = "'wght' 600"; fontFeatureSettings = "lnum"; textSize = size }

    private fun set(text: CharSequence, paint: TextPaint, width: Int) = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setLineSpacing(0f, 1.25f).build()

    private fun note(text: String, maxW: Int, maxH: Int): Bitmap {
        val w = min(maxW, (maxH / 1.414f).toInt()).coerceAtLeast(1); val h = (w * 1.414f).toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.eraseColor(0xFFFBFAF5.toInt())
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6A645A.toInt(); textSize = w * .055f }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, (w * .7f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        Canvas(out).run { translate(w * .15f, (h - layout.height) / 2f); layout.draw(this) }
        return out
    }

    /** Moves the picture to graphics memory now, so the first frame of a page turn is not late. */
    private fun Bitmap.onScreen(): Bitmap = copy(Bitmap.Config.HARDWARE, false) ?: this

    private fun Bitmap.shrink(maxW: Int, maxH: Int): Bitmap {
        val k = min(maxW / width.toFloat(), maxH / height.toFloat())
        var from = this
        // Halving step by step keeps thin pen strokes; one big jump would skip pixels.
        while (from.width * .5f > width * k) from = Bitmap.createScaledBitmap(from, from.width / 2, from.height / 2, true)
        return Bitmap.createScaledBitmap(from, max(1, (width * k).toInt()), max(1, (height * k).toInt()), true)
    }

    private fun key(text: String) =
        MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).take(16).joinToString("") { "%02x".format(it) }

    companion object {
        private const val MAX_SIDE = 4096
        private const val PAPER = 1.414f

        fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

        private fun cropShare(edit: Edit): Float {
            val c = edit.corners ?: return 1f
            val w = max(c[1][0] - c[0][0], c[2][0] - c[3][0]); val h = max(c[3][1] - c[0][1], c[2][1] - c[1][1])
            return max(w, h).coerceIn(.2f, 1f)
        }
    }
}

/** Lyrics that scroll down, with the writing on them. Laid out [WIDTH] units wide and drawn [k] times as big. */
class LongPage(private val text: Layout, private val ink: Ink, val k: Float) {
    /** In pixels, with some empty paper after the last line. */
    val height = (TOP + text.height + 400) * k
    /** Where text and writing are over, in units. */
    val end = max(TOP + text.height, ink.bottom)

    /** The top of the text line at [y], in units. */
    fun lineTop(y: Float) = TOP + text.getLineTop(text.getLineForVertical((y - TOP).toInt()))

    fun draw(canvas: Canvas) {
        canvas.save()
        canvas.scale(k, k)
        canvas.translate(SIDE, TOP)
        text.draw(canvas)
        canvas.translate(-SIDE, -TOP)
        ink.draw(canvas)
        canvas.restore()
    }

    companion object { const val WIDTH = 1000f; const val SIDE = 80f; const val TOP = 120f }
}

/** Where each point of the original lands on the edited page. */
class Geometry(srcW: Int, srcH: Int, edit: Edit, maxW: Int, maxH: Int) {
    val matrix = Matrix()
    val width: Int
    val height: Int

    init {
        val c = edit.corners?.takeIf { it.size == 4 && it.all { p -> p.size == 2 } } ?: WHOLE
        val p = c.flatMap { listOf(it[0] * srcW, it[1] * srcH) }.toFloatArray()
        fun side(a: Int, b: Int) = hypot(p[2 * a] - p[2 * b], p[2 * a + 1] - p[2 * b + 1])
        val cw = max(8f, max(side(0, 1), side(3, 2))); val ch = max(8f, max(side(0, 3), side(1, 2)))
        val flipped = (edit.rotation / 90f).roundToInt() % 2 != 0
        val w = if (flipped) ch else cw; val h = if (flipped) cw else ch
        val k = min(maxW / w, maxH / h)
        width = max(1, (w * k).toInt()); height = max(1, (h * k).toInt())
        matrix.setPolyToPoly(p, 0, floatArrayOf(0f, 0f, cw, 0f, cw, ch, 0f, ch), 0, 4)
        matrix.postTranslate(-cw / 2, -ch / 2)
        matrix.postRotate(edit.rotation)
        matrix.postTranslate(w / 2, h / 2)
        matrix.postScale(k, k)
    }

    companion object {
        val WHOLE = listOf(listOf(0f, 0f), listOf(1f, 0f), listOf(1f, 1f), listOf(0f, 1f))
    }
}
