package io.github.jvrs0.mh4u

import org.junit.Assert.*
import org.junit.Test

class ItemBoxTest {
    @Test
    fun addAndRemoveTouchOneSlotOnly() {
        val data = ByteArray(Codec.SIZE)
        val out = ItemBox.add(data, 300, 10)!!
        assertEquals(listOf(ItemBox.Slot(0, 300, 10)), ItemBox.read(out))
        assertTrue(data.indices.filter { data[it] != out[it] }.all { it in ItemBox.START until ItemBox.START + 4 })
        assertArrayEquals(data, ItemBox.set(out, 0, 300, 0))
    }
}
