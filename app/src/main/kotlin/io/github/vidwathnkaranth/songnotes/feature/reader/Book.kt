package io.github.vidwathnkaranth.songnotes.feature.reader

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

/** What is visible at one time: one page, or two side by side. Never pages of two songs. */
data class Sheet(val song: Song, val songIndex: Int, val pages: List<Page>, val first: Int, val endsSong: Boolean)

/** A setlist becomes one long book. Songs without pages are skipped. */
fun sheetsOf(songs: List<Song>, twoPages: Boolean): List<Sheet> = songs.flatMapIndexed { s, song ->
    val groups = song.pages.withIndex().chunked(if (twoPages) 2 else 1)
    groups.mapIndexed { i, g -> Sheet(song, s, g.map { it.value }, g[0].index, i == groups.lastIndex) }
}

/** Stage lock: ignores a second turn that comes too soon after the last one. */
class TurnGuard {
    private var last = Long.MIN_VALUE / 2
    fun allows(now: Long, gapMs: Long) = now - last >= gapMs
    fun turned(now: Long) { last = now }
}

/**
 * Where the reader is in the book. [pos] runs from 0 to the last sheet; 1.4 means sheet 1 is
 * 40% turned towards sheet 2. Drawing reads only [pos], so a turn never causes a new layout.
 */
class Book(private val scope: CoroutineScope, start: Int) {
    var pos by mutableFloatStateOf(start.toFloat()); private set
    /** Where the book is or is heading. Half steps only happen in half-page mode. */
    var target by mutableFloatStateOf(start.toFloat()); private set
    var count by mutableIntStateOf(0)
    var halfSteps by mutableStateOf(false)
    var animated by mutableStateOf(true)
    /** How far the corner lifts while curling, and whether the bottom corner was taken. */
    var lift by mutableFloatStateOf(LIFT)
    var fromBottom by mutableStateOf(true)
    private var job: Job? = null

    val sheet get() = floor(target).toInt().coerceIn(0, (count - 1).coerceAtLeast(0))

    fun canTurn(dir: Int) = if (dir > 0) target < count - 1 else target > 0

    /** Returns false at either end of the book. */
    fun turn(dir: Int, fromGesture: Boolean = false): Boolean {
        if (!canTurn(dir)) return false
        if (!fromGesture) { lift = LIFT; fromBottom = true }
        val step = if (halfSteps) .5f else 1f
        glide((target + dir * step).coerceIn(0f, count - 1f), step)
        return true
    }

    fun drag(dir: Int, share: Float) {
        job?.cancel()
        pos = target + dir * share.coerceIn(0f, 1f)
    }

    fun settle() = glide(target, 1f)

    fun jump(to: Int) { job?.cancel(); target = to.toFloat(); pos = target }

    private fun glide(to: Float, step: Float) {
        job?.cancel()
        // A turn started during another one takes over at once instead of queueing.
        if (abs(to - pos) > step) pos = to - sign(to - pos) * step
        target = to
        if (!animated) { pos = to; return }
        val ms = (Motion.PAGE * abs(to - pos) / step).toInt().coerceAtLeast(90)
        job = scope.launch { animate(pos, to, animationSpec = tween(ms, easing = FastOutSlowInEasing)) { v, _ -> pos = v } }
    }

    private companion object { const val LIFT = .16f }
}

/** Keeps the part of [shape] on one side of a line through [at] with direction [normal]. */
fun cut(shape: List<Offset>, at: Offset, normal: Offset, front: Boolean): List<Offset> {
    val s = if (front) 1f else -1f
    fun side(p: Offset) = s * ((p.x - at.x) * normal.x + (p.y - at.y) * normal.y)
    return buildList {
        shape.forEachIndexed { i, a ->
            val b = shape[(i + 1) % shape.size]
            val da = side(a); val db = side(b)
            if (da >= 0) add(a)
            if (da > 0 && db < 0 || da < 0 && db > 0) add(a + (b - a) * (da / (da - db)))
        }
    }
}

fun mirror(p: Offset, at: Offset, normal: Offset): Offset {
    val d = (p.x - at.x) * normal.x + (p.y - at.y) * normal.y
    return Offset(p.x - 2 * d * normal.x, p.y - 2 * d * normal.y)
}
