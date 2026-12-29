package io.github.jvrs0.mh4u

import org.junit.Assert.*
import org.junit.Test

class ProfileTest {
    private val data = ByteArray(Codec.SIZE).also { it[Profile.NAME] = 'A'.code.toByte(); it[Profile.HR] = 1 }
    private fun changed(out: ByteArray) = data.indices.filter { data[it] != out[it] }

    @Test
    fun onlyEditedFieldChanges() {
        val p = Profile.read(data)
        assertArrayEquals(data, p.applyTo(data))
        val out = p.copy(zenny = "99999999").applyTo(data)!!
        assertTrue(changed(out).all { it in Profile.ZENNY until Profile.ZENNY + 4 })
        assertEquals("99999999", Profile.read(out).zenny)
        assertEquals("Budi", Profile.read(p.copy(name = "Budi").applyTo(data)!!).name)
    }

    @Test
    fun invalidInputRejected() {
        val p = Profile.read(data)
        assertNull(p.copy(hr = "1000").applyTo(data))
        assertNull(p.copy(zenny = "").applyTo(data))
        assertNull(p.copy(name = "12345678901").applyTo(data))
    }
}
