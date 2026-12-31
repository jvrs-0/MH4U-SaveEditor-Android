package io.github.jvrs0.mh4u

/** Slot item (ID u16, jumlah u16): Item Box 1400 slot dan 4 pouch x 8 slot. */
object ItemBox {
    const val SLOTS = 1400
    const val START = 8 + 0x15E
    const val POUCH_SLOTS = 8
    val POUCHES = intArrayOf(8 + 51988, 8 + 52020, 8 + 52052, 8 + 51956) // Item 1-3, Gunner

    data class Slot(val index: Int, val id: Int, val count: Int)

    private fun u16(d: ByteArray, at: Int) = (d[at].toInt() and 255) or ((d[at + 1].toInt() and 255) shl 8)
    private fun put(d: ByteArray, at: Int, id: Int, count: Int) {
        d[at] = id.toByte(); d[at + 1] = (id shr 8).toByte()
        d[at + 2] = count.toByte(); d[at + 3] = (count shr 8).toByte()
    }

    fun slot(d: ByteArray, i: Int, base: Int = START) = Slot(i, u16(d, base + i * 4), u16(d, base + i * 4 + 2))

    fun read(d: ByteArray) = (0 until SLOTS).map { slot(d, it) }.filter { it.id != 0 || it.count != 0 }

    /** Salinan data dengan satu slot diubah; jumlah 0 mengosongkan slot. */
    fun set(d: ByteArray, i: Int, id: Int, count: Int, base: Int = START): ByteArray {
        val c = count.coerceIn(0, 99)
        return d.clone().also { put(it, base + i * 4, if (c == 0) 0 else id, c) }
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

    /** Preset: lewati item yang sudah cukup. Mengembalikan data dan jumlah item yang tidak muat. */
    fun addAll(d: ByteArray, ids: List<Int>, count: Int): Pair<ByteArray, Int> {
        var out = d
        var failed = 0
        for (id in ids) {
            if (read(out).any { it.id == id && it.count >= count }) continue
            val next = add(out, id, count)
            if (next == null) failed++ else out = next
        }
        return out to failed
    }

    fun fill(d: ByteArray, match: (Int) -> Boolean): ByteArray {
        val out = d.clone()
        read(d).filter { it.id != 0 && match(it.id) }.forEach { put(out, START + it.index * 4, it.id, 99) }
        return out
    }

    /** Gabungkan item ganda, maksimal 99 per slot; total jumlah tidak berkurang. */
    fun merge(d: ByteArray): ByteArray {
        val total = LinkedHashMap<Int, Int>()
        read(d).filter { it.id != 0 }.forEach { total[it.id] = (total[it.id] ?: 0) + it.count }
        val out = clearBox(d)
        var i = 0
        for ((id, sum) in total) {
            var left = sum
            while (left > 0 && i < SLOTS) {
                put(out, START + i * 4, id, minOf(left, 99))
                left -= 99; i++
            }
        }
        return out
    }

    fun clearBox(d: ByteArray) = d.clone().also { it.fill(0, START, START + SLOTS * 4) }

    fun clearPouches(d: ByteArray, which: List<Int> = POUCHES.indices.toList()) = d.clone().also { out ->
        which.forEach { out.fill(0, POUCHES[it], POUCHES[it] + POUCH_SLOTS * 4) }
    }
}
