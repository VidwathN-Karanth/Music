package io.github.vidwathnkaranth.songnotes.core.storage

import java.io.OutputStream
import java.util.Locale

/**
 * Writes a PDF that is one JPEG picture per page. Android's own PDF maker stores photos
 * without packing them, which makes files many times bigger.
 */
class PdfWriter(private val out: OutputStream) {
    private var at = 0L
    // Where each numbered part of the file starts. 1 and 2 are the contents list, written last.
    private val starts = mutableListOf(0L, 0L)
    private val pages = mutableListOf<Int>()

    init { put("%PDF-1.4\n") }

    private fun put(bytes: ByteArray) { out.write(bytes); at += bytes.size }
    private fun put(text: String) = put(text.toByteArray(Charsets.ISO_8859_1))
    private fun part(number: Int, head: String, body: ByteArray? = null) {
        starts[number - 1] = at
        put("$number 0 obj\n$head\n")
        if (body != null) { put("stream\n"); put(body); put("\nendstream\n") }
        put("endobj\n")
    }
    private fun next(): Int { starts += 0L; return starts.size }

    /** Sized like A4 paper across the page. */
    fun page(jpeg: ByteArray, width: Int, height: Int) {
        val w = if (width > height) 842 else 595
        val h = String.format(Locale.ROOT, "%.2f", w.toFloat() * height / width)
        val page = next(); val picture = next(); val drawing = next()
        val draw = "q $w 0 0 $h 0 0 cm /P Do Q".toByteArray()
        part(page, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] /Resources << /XObject << /P $picture 0 R >> >> /Contents $drawing 0 R >>")
        part(picture, "<< /Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpeg.size} >>", jpeg)
        part(drawing, "<< /Length ${draw.size} >>", draw)
        pages += page
    }

    fun finish() {
        part(1, "<< /Type /Catalog /Pages 2 0 R >>")
        part(2, "<< /Type /Pages /Count ${pages.size} /Kids [${pages.joinToString(" ") { "$it 0 R" }}] >>")
        val list = at
        put("xref\n0 ${starts.size + 1}\n0000000000 65535 f \n")
        starts.forEach { put(String.format(Locale.ROOT, "%010d 00000 n \n", it)) }
        put("trailer\n<< /Size ${starts.size + 1} /Root 1 0 R >>\nstartxref\n$list\n%%EOF\n")
        out.flush()
    }
}
