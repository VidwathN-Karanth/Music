package io.github.vidwathnkaranth.songnotes.core.render

import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Photo cleanup, rewritten from `reference/cleanup.py`. Plain arrays only, so it can be tested
 * against the sample page without a phone. Pixels are ARGB as Android stores them.
 */
class Flat(val w: Int, val h: Int, val rgb: IntArray, val dark: ByteArray) {
    /** 1.0 is the 1600-pixel photo the numbers were tuned on. */
    val scale = max(w, h) / 1600f
}

private const val SURE = 135
private const val MAYBE = 180
private const val VISIBLE = 212

private fun Byte.u() = toInt() and 0xFF

/** Divides out the paper colour, so shadows disappear and paper becomes evenly white. */
fun flatten(w: Int, h: Int, src: IntArray): Flat {
    // The tuned sizes belong to a 400-pixel picture, so the paper is always estimated at that size.
    val k = max(1f, max(w, h) / 400f)
    val sw = max(1, (w / k).roundToInt())
    val sh = max(1, (h / k).roundToInt())
    val paper = Array(3) { c ->
        val small = shrink(w, h, src, sw, sh, 16 - 8 * c)
        blur(median(close(small, sw, sh), sw, sh, 10), sw, sh, 8f)
    }
    val out = IntArray(w * h)
    val dark = ByteArray(w * h)
    val x0 = IntArray(w); val x1 = IntArray(w); val fx = FloatArray(w)
    for (x in 0 until w) {
        val p = ((x + .5f) * sw / w - .5f).coerceIn(0f, sw - 1f)
        x0[x] = p.toInt(); x1[x] = min(x0[x] + 1, sw - 1); fx[x] = p - x0[x]
    }
    for (y in 0 until h) {
        val p = ((y + .5f) * sh / h - .5f).coerceIn(0f, sh - 1f)
        val a = p.toInt() * sw; val b = min(p.toInt() + 1, sh - 1) * sw; val fy = p - p.toInt()
        for (x in 0 until w) {
            val i = y * w + x
            val px = src[i]
            var res = 0xFF; var least = 255
            for (c in 0..2) {
                val g = paper[c]
                val top = g[a + x0[x]].u() * (1 - fx[x]) + g[a + x1[x]].u() * fx[x]
                val low = g[b + x0[x]].u() * (1 - fx[x]) + g[b + x1[x]].u() * fx[x]
                val bg = max(1f, top * (1 - fy) + low * fy)
                val v = min(255, (((px shr (16 - 8 * c)) and 0xFF) * 255f / bg + .5f).toInt())
                res = (res shl 8) or v
                if (v < least) least = v
            }
            out[i] = res
            dark[i] = least.toByte()  // the darkest channel keeps red ink from looking faint
        }
    }
    val scale = max(w, h) / 1600f
    return Flat(w, h, out, blur(dark, w, h, .7f * scale))
}

/**
 * How much of each pixel to keep, 0 to 255. A faint mark stays only if it touches definite ink.
 * Dots change the octave, so the minimum size is tiny: never raise it to remove specks.
 */
fun inkMask(flat: Flat): ByteArray {
    val w = flat.w; val h = flat.h; val n = w * h
    val need = max(1, (4 * flat.scale * flat.scale).roundToInt())
    val keep = ByteArray(n)
    val seen = BooleanArray(n)
    val queue = IntArray(n)
    for (start in 0 until n) {
        if (seen[start] || flat.dark[start].u() >= MAYBE) continue
        var head = 0; var tail = 0; var sure = 0
        queue[tail++] = start; seen[start] = true
        while (head < tail) {
            val i = queue[head++]
            if (flat.dark[i].u() < SURE) sure++
            val x = i % w; val y = i / w
            for (ny in max(0, y - 1)..min(h - 1, y + 1)) for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                val j = ny * w + nx
                if (!seen[j] && flat.dark[j].u() < MAYBE) { seen[j] = true; queue[tail++] = j }
            }
        }
        if (sure >= need) for (q in 0 until tail) keep[queue[q]] = -1
    }
    val grown = grow(keep, w, h, max(1, flat.scale.roundToInt()))
    return blur(grown, w, h, .8f * flat.scale)
}

/**
 * The final picture. [mask] comes from [inkMask]; [restore] marks places the user brushed over
 * to bring back what Clean removed.
 */
fun finish(flat: Flat, mode: CleanMode, black: Float, white: Float, mask: ByteArray?, restore: ByteArray?): IntArray {
    val lut = levels(black, white)
    val out = IntArray(flat.rgb.size)
    for (i in out.indices) {
        val px = flat.rgb[i]
        var r = lut[(px shr 16) and 0xFF]; var g = lut[(px shr 8) and 0xFF]; var b = lut[px and 0xFF]
        if (mode == CleanMode.bw) { r = min(r, min(g, b)); g = r; b = r }
        if (mask != null) {
            val a = max(mask[i].u(), restore?.get(i)?.u() ?: 0)
            if (a < 255) {
                r = 255 - (255 - r) * a / 255; g = 255 - (255 - g) * a / 255; b = 255 - (255 - b) * a / 255
            }
        }
        out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    return out
}

/** [color] wherever Clean took something away that a person could have seen; clear elsewhere. */
fun removedMarks(flat: Flat, mask: ByteArray, restore: ByteArray?, color: Int): IntArray =
    IntArray(mask.size) { i ->
        val gone = flat.dark[i].u() < VISIBLE && mask[i].u() < 96 && (restore?.get(i)?.u() ?: 0) < 128
        if (gone) color else 0
    }

/** For **Original**, where only the two sliders act. */
fun applyLevels(px: IntArray, black: Float, white: Float) {
    if (black <= 0f && white >= 1f) return
    val lut = levels(black, white)
    for (i in px.indices) {
        val p = px[i]
        px[i] = (0xFF shl 24) or (lut[(p shr 16) and 0xFF] shl 16) or (lut[(p shr 8) and 0xFF] shl 8) or lut[p and 0xFF]
    }
}

private fun levels(black: Float, white: Float): IntArray {
    val range = max(.02f, white - black)
    return IntArray(256) { (((it / 255f - black) / range).coerceIn(0f, 1f) * 255).toInt() }
}

/** True when ink runs into the edge of the photo, so part of the page may be missing. */
fun touchesEdge(flat: Flat): Boolean {
    val inset = max(1, (max(flat.w, flat.h) * .004f).roundToInt())
    fun side(length: Int, at: (Int) -> Int): Boolean {
        var runs = 0; var inside = false
        for (i in inset until length - inset) {
            val ink = flat.dark[at(i)].u() < SURE
            if (ink && !inside) runs++
            inside = ink
        }
        return runs >= 3
    }
    val w = flat.w; val h = flat.h
    return side(w) { inset * w + it } || side(w) { (h - 1 - inset) * w + it } ||
        side(h) { it * w + inset } || side(h) { it * w + w - 1 - inset }
}

/**
 * The four corners of a sheet of paper, as fractions, or null when no edges are visible.
 * ponytail: brightest large shape with four straight sides; use a line detector if white paper
 * on a white table turns out to matter.
 */
fun findPaper(w: Int, h: Int, px: IntArray): List<List<Float>>? {
    val k = max(1f, max(w, h) / 320f)
    val sw = (w / k).roundToInt(); val sh = (h / k).roundToInt()
    val c = Array(3) { shrink(w, h, px, sw, sh, 16 - 8 * it) }
    val lum = blur(ByteArray(sw * sh) { ((c[0][it].u() * 54 + c[1][it].u() * 183 + c[2][it].u() * 19) shr 8).toByte() }, sw, sh, 2f)
    val limit = otsu(lum)
    val seen = BooleanArray(lum.size); val queue = IntArray(lum.size)
    var best = 0; var quad = IntArray(0); var rim = 0
    for (start in lum.indices) {
        if (seen[start] || lum[start].u() <= limit) continue
        var head = 0; var tail = 0
        queue[tail++] = start; seen[start] = true
        val q = intArrayOf(start, start, start, start)
        var atRim = 0
        while (head < tail) {
            val i = queue[head++]; val x = i % sw; val y = i / sw
            if (x == 0 || y == 0 || x == sw - 1 || y == sh - 1) atRim++
            if (x + y < q[0] % sw + q[0] / sw) q[0] = i
            if (x - y > q[1] % sw - q[1] / sw) q[1] = i
            if (x + y > q[2] % sw + q[2] / sw) q[2] = i
            if (x - y < q[3] % sw - q[3] / sw) q[3] = i
            if (x > 0) (i - 1).let { if (!seen[it] && lum[it].u() > limit) { seen[it] = true; queue[tail++] = it } }
            if (x < sw - 1) (i + 1).let { if (!seen[it] && lum[it].u() > limit) { seen[it] = true; queue[tail++] = it } }
            if (y > 0) (i - sw).let { if (!seen[it] && lum[it].u() > limit) { seen[it] = true; queue[tail++] = it } }
            if (y < sh - 1) (i + sw).let { if (!seen[it] && lum[it].u() > limit) { seen[it] = true; queue[tail++] = it } }
        }
        if (tail > best) { best = tail; quad = q; rim = atRim }
    }
    // Paper running out of the photo has no edges to find.
    if (quad.isEmpty() || rim > (sw + sh) * 2 * .3f) return null
    val xs = quad.map { it % sw }; val ys = quad.map { it / sw }
    var area = 0f
    for (i in 0..3) { val j = (i + 1) % 4; area += xs[i] * ys[j] - xs[j] * ys[i] }
    area = abs(area) / 2
    val whole = sw * sh
    // Writing leaves holes in the paper, and a shape that is not four-sided overfills its corners.
    if (area < whole * .2f || area > whole * .96f || best < area * .75f || best > area * 1.12f) return null
    return quad.indices.map { listOf((xs[it] + .5f) / sw, (ys[it] + .5f) / sh) }
}

private fun otsu(v: ByteArray): Int {
    val hist = IntArray(256); v.forEach { hist[it.u()]++ }
    val sum = hist.indices.sumOf { it * hist[it].toDouble() }
    var below = 0; var sumBelow = 0.0; var best = 0.0; var at = 127
    for (t in 0..255) {
        below += hist[t]; if (below == 0) continue
        val above = v.size - below; if (above == 0) break
        sumBelow += t * hist[t].toDouble()
        val d = sumBelow / below - (sum - sumBelow) / above
        val between = below.toDouble() * above * d * d
        if (between > best) { best = between; at = t }
    }
    return at
}

// ---- building blocks ----

private fun shrink(w: Int, h: Int, src: IntArray, sw: Int, sh: Int, shift: Int): ByteArray {
    val out = ByteArray(sw * sh)
    for (y in 0 until sh) {
        val y0 = y * h / sh; val y1 = max(y0 + 1, (y + 1) * h / sh)
        for (x in 0 until sw) {
            val x0 = x * w / sw; val x1 = max(x0 + 1, (x + 1) * w / sw)
            var sum = 0
            for (yy in y0 until y1) for (xx in x0 until x1) sum += (src[yy * w + xx] shr shift) and 0xFF
            val n = (y1 - y0) * (x1 - x0)
            out[y * sw + x] = ((sum + n / 2) / n).toByte()
        }
    }
    return out
}

/** Erases writing: grows the bright paper over dark marks, then shrinks it back. */
private fun close(v: ByteArray, w: Int, h: Int) = ellipse(ellipse(v, w, h, true), w, h, false)

private fun ellipse(v: ByteArray, w: Int, h: Int, brightest: Boolean): ByteArray {
    val r = 12
    val half = IntArray(2 * r + 1) { (r * sqrt((r * r - (it - r) * (it - r)) / (r * r).toFloat())).roundToInt() }
    val out = IntArray(v.size) { if (brightest) 0 else 255 }
    val row = IntArray(v.size)
    for (width in half.distinct()) {
        for (y in 0 until h) for (x in 0 until w) {
            var m = if (brightest) 0 else 255
            for (i in y * w + max(0, x - width)..y * w + min(w - 1, x + width)) {
                val p = v[i].u(); if (if (brightest) p > m else p < m) m = p
            }
            row[y * w + x] = m
        }
        for (d in half.indices) if (half[d] == width) for (y in max(0, r - d) until min(h, h + r - d)) {
            val from = (y + d - r) * w
            for (x in 0 until w) {
                val p = row[from + x]; val i = y * w + x
                if (if (brightest) p > out[i] else p < out[i]) out[i] = p
            }
        }
    }
    return ByteArray(v.size) { out[it].toByte() }
}

private fun median(v: ByteArray, w: Int, h: Int, r: Int): ByteArray {
    val out = ByteArray(v.size); val half = (2 * r + 1) * (2 * r + 1) / 2
    val hist = IntArray(256)
    for (y in 0 until h) {
        hist.fill(0)
        for (dy in -r..r) for (dx in -r..r) hist[v[(y + dy).coerceIn(0, h - 1) * w + dx.coerceIn(0, w - 1)].u()]++
        for (x in 0 until w) {
            var sum = 0; var m = 0
            while (true) { sum += hist[m]; if (sum > half) break; m++ }
            out[y * w + x] = m.toByte()
            val gone = (x - r).coerceIn(0, w - 1); val next = (x + r + 1).coerceIn(0, w - 1)
            for (dy in -r..r) {
                val line = (y + dy).coerceIn(0, h - 1) * w
                hist[v[line + gone].u()]--; hist[v[line + next].u()]++
            }
        }
    }
    return out
}

private fun blur(v: ByteArray, w: Int, h: Int, sigma: Float): ByteArray {
    val r = ceil(sigma * 3 - .5f).toInt().coerceAtLeast(1)
    val k = FloatArray(2 * r + 1) { exp(-(it - r) * (it - r) / (2 * sigma * sigma)) }
    val total = k.sum(); for (i in k.indices) k[i] /= total
    fun mirror(i: Int, n: Int): Int { if (n == 1) return 0; var j = abs(i); if (j >= n) j = 2 * n - 2 - j; return j.coerceIn(0, n - 1) }
    val mid = FloatArray(v.size)
    for (y in 0 until h) for (x in 0 until w) {
        var s = 0f
        if (x >= r && x < w - r) for (d in -r..r) s += k[d + r] * v[y * w + x + d].u()
        else for (d in -r..r) s += k[d + r] * v[y * w + mirror(x + d, w)].u()
        mid[y * w + x] = s
    }
    val out = ByteArray(v.size); val line = FloatArray(w)
    for (y in 0 until h) {
        line.fill(0f)
        for (d in -r..r) { val from = mirror(y + d, h) * w; val f = k[d + r]; for (x in 0 until w) line[x] += f * mid[from + x] }
        for (x in 0 until w) out[y * w + x] = floor(line[x] + .5f).toInt().coerceIn(0, 255).toByte()
    }
    return out
}

private fun grow(v: ByteArray, w: Int, h: Int, r: Int): ByteArray {
    val out = ByteArray(v.size)
    for (y in 0 until h) for (x in 0 until w) if (v[y * w + x].toInt() != 0) {
        for (ny in max(0, y - r)..min(h - 1, y + r)) for (nx in max(0, x - r)..min(w - 1, x + r)) out[ny * w + nx] = -1
    }
    return out
}
