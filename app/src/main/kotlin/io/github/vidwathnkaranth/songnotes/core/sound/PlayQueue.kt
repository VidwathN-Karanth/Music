package io.github.vidwathnkaranth.songnotes.core.sound

import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Song
import kotlin.random.Random

/** One recording in the queue. [key] tells two places with the same recording apart. */
data class Queued(val key: Long, val songId: String, val track: AudioTrack)

/** Off plays to the end of the queue and stops there. */
enum class Repeat(val label: String) { Off("Repeat off"), All("Repeat all"), One("Repeat this") }

/**
 * What plays after what. [at] is the place that plays now.
 * [order] is the order to go back to when shuffle is switched off, and null while it is off.
 * Every change gives a new queue in which the same recording still plays.
 */
data class PlayQueue(val items: List<Queued> = emptyList(), val at: Int = 0, val order: List<Queued>? = null) {
    val now get() = items.getOrNull(at)
    val next get() = items.drop(at + 1)
    val shuffled get() = order != null

    private fun with(new: List<Queued>, order: List<Queued>? = this.order) =
        PlayQueue(new, new.indexOfFirst { it.key == now?.key }.coerceAtLeast(0), order)

    fun playing(key: Long) = copy(at = items.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: at)

    fun shuffle(on: Boolean, random: Random = Random.Default): PlayQueue = when {
        on == shuffled -> this
        on -> with(listOfNotNull(now) + items.filter { it.key != now?.key }.shuffled(random), items)
        else -> with(order.orEmpty(), null)
    }

    /** [soon]: right after the one that plays now. Otherwise at the very end. */
    fun add(new: List<Queued>, soon: Boolean): PlayQueue {
        fun List<Queued>.plus() = if (soon) { val i = indexOfFirst { it.key == now?.key } + 1; take(i) + new + drop(i) } else this + new
        return with(items.plus(), order?.plus())
    }

    /** Never takes out the one that plays now. */
    fun without(key: Long) = if (key == now?.key) this else with(items.filter { it.key != key }, order?.filter { it.key != key })

    /** What comes after the one that plays now, in the order of [keys]. Anything they do not name comes last. */
    fun orderNext(keys: List<Long>): PlayQueue {
        val place = keys.withIndex().associate { it.value to it.index }
        return with(items.take(at + 1) + next.sortedBy { place[it.key] ?: Int.MAX_VALUE })
    }

    /** Follows the library: new names come along, deleted recordings go. Null when the one that plays now is gone. */
    fun refreshed(songs: List<Song>): PlayQueue? {
        val tracks = songs.associate { s -> s.id to s.audio.associateBy { it.id } }
        fun fresh(list: List<Queued>) = list.mapNotNull { q -> tracks[q.songId]?.get(q.track.id)?.let { q.copy(track = it) } }
        val left = fresh(items)
        return if (left.none { it.key == now?.key }) null else with(left, order?.let(::fresh))
    }
}
