package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.sound.PlayQueue
import io.github.vidwathnkaranth.songnotes.core.sound.Queued
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlayQueueTest {
    private fun track(n: Int, name: String = "$n") = AudioTrack("t$n", "$n.m4a", name)
    private fun q(n: Int) = Queued(n.toLong(), "s$n", track(n))
    private val queue = PlayQueue((1..6).map(::q), 2)
    private fun PlayQueue.keys() = items.map { it.key.toInt() }

    @Test fun `shuffle keeps the song that plays, loses none and goes back to the old order`() {
        val mixed = queue.shuffle(true, Random(4))
        assertEquals(3L, mixed.now?.key)
        assertEquals(0, mixed.at)
        assertEquals((1..6).toSet(), mixed.keys().toSet())
        assertTrue(mixed.keys() != queue.keys())
        val later = mixed.playing(mixed.items[4].key)
        val back = later.shuffle(false)
        assertEquals(queue.keys(), back.keys())
        assertEquals(later.now, back.now)
    }

    @Test fun `play next comes right after the current song, also after shuffle is switched off`() {
        assertEquals(listOf(1, 2, 3, 9, 4, 5, 6), queue.add(listOf(q(9)), true).keys())
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 9), queue.add(listOf(q(9)), false).keys())
        val mixed = queue.shuffle(true, Random(4)).add(listOf(q(9)), true)
        assertEquals(9, mixed.keys()[1])
        assertEquals(listOf(1, 2, 3, 9, 4, 5, 6), mixed.shuffle(false).keys())
    }

    @Test fun `moving and removing never change what plays now`() {
        // 1 has already played and 7 is not there, so neither changes anything.
        val moved = queue.orderNext(listOf(6, 1, 7, 4))
        assertEquals(listOf(1, 2, 3, 6, 4, 5), moved.keys())
        assertEquals(3L, moved.now?.key)
        val fewer = queue.without(1).without(3)
        assertEquals(listOf(2, 3, 4, 5, 6), fewer.keys())
        assertEquals(3L, fewer.now?.key)
    }

    @Test fun `the queue follows the library`() {
        fun song(n: Int, name: String = "$n") = Song("f$n", SongFile(id = "s$n", title = "Song $n", audio = listOf(track(n, name))))
        val left = queue.refreshed(listOf(song(1), song(3, "New name"), song(5)))!!
        assertEquals(listOf(1, 3, 5), left.keys())
        assertEquals("New name", left.now?.track?.label)
        assertNull(queue.refreshed(listOf(song(1))))
    }
}
