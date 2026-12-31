package io.github.jvrs0.mh4u

/** Item Box: 1400 slot x (ID u16, jumlah u16), sama seperti versi web. */
object ItemBox {
    const val SLOTS = 1400
    const val START = 8 + 0x15E

    data class Slot(val index: Int, val id: Int, val count: Int)

    private fun u16(d: ByteArray, at: Int) = (d[at].toInt() and 255) or ((d[at + 1].toInt() and 255) shl 8)

    fun slot(d: ByteArray, i: Int) = Slot(i, u16(d, START + i * 4), u16(d, START + i * 4 + 2))

    fun read(d: ByteArray) = (0 until SLOTS).map { slot(d, it) }.filter { it.id != 0 || it.count != 0 }

    /** Salinan data dengan satu slot diubah; jumlah 0 mengosongkan slot. */
    fun set(d: ByteArray, i: Int, id: Int, count: Int): ByteArray {
        val c = count.coerceIn(0, 99)
        val v = if (c == 0) 0 else id
        val out = d.clone()
        val at = START + i * 4
        out[at] = v.toByte()
        out[at + 1] = (v shr 8).toByte()
        out[at + 2] = c.toByte()
        out[at + 3] = 0
        return out
    }

    /** Isi tumpukan item yang sama (< 99) atau slot kosong pertama; null jika penuh. */
    fun add(d: ByteArray, id: Int, count: Int): ByteArray? {
        var free = -1
        for (i in 0 until SLOTS) {
            val s = slot(d, i)
            if (s.id == id && s.count < 99) return set(d, i, id, count)
            if (free < 0 && s.id == 0 && s.count == 0) free = i
        }
        return if (free < 0) null else set(d, free, id, count)
    }
}
