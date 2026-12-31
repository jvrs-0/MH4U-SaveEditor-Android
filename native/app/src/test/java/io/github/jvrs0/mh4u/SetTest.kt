package io.github.jvrs0.mh4u

import org.junit.Assert.assertEquals
import org.junit.Test

class SetTest {
    @Test fun addSetMengisiSlotDanLoadout() {
        val d = ByteArray(Equip.at(Equip.SLOTS))
        val out = Equip.addSet(d, listOf(11, 12, 0, 0, 0), true)!!
        assertEquals(5, Equip.type(out, 0))
        assertEquals(1, Equip.type(out, 1))
        assertEquals(0, Codec.u16(out, Equip.WORN + 5 * 2))
        assertEquals(1, Codec.u16(out, Equip.WORN + 1 * 2))
    }
}
