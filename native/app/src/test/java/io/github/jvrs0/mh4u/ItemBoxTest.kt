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

class ItemBulkTest {
    @Test
    fun mergeKeepsTotalAndPouchStaysSeparate() {
        var d = ItemBox.set(ByteArray(Codec.SIZE), 3, 8, 60)
        d = ItemBox.set(d, 9, 8, 50)
        assertEquals(listOf(99, 11), ItemBox.read(ItemBox.merge(d)).map { it.count })
        val p = ItemBox.set(d, 0, 8, 5, ItemBox.POUCHES[3])
        assertEquals(ItemBox.read(d), ItemBox.read(p))
        assertArrayEquals(d, ItemBox.clearPouches(p))
    }
}
