package io.github.jvrs0.mh4u

/** Field profil (offset absolut di data hasil dekripsi). */
data class Profile(val name: String, val zenny: String, val hr: String, val hrp: String) {

    /** Salinan data dengan field yang berubah saja ditulis; null jika ada isian tidak valid. */
    fun applyTo(data: ByteArray): ByteArray? {
        val old = read(data)
        val out = data.clone()
        fun number(text: String, previous: String, at: Int, range: LongRange): Boolean {
            if (text == previous) return true
            val v = text.toLongOrNull()?.takeIf { it in range } ?: return false
            for (i in 0..3) out[at + i] = (v shr (8 * i)).toByte()
            return true
        }
        if (name != old.name) {
            if (name.isEmpty() || name.length > 10 || name.any { it == '\u0000' || it.isSurrogate() }) return null
            for (i in 0 until 12) {
                val c = if (i < name.length) name[i].code else 0
                out[NAME + i * 2] = c.toByte()
                out[NAME + i * 2 + 1] = (c shr 8).toByte()
            }
        }
        val ok = number(zenny, old.zenny, ZENNY, 0L..99_999_999L) &&
            number(hr, old.hr, HR, 1L..999L) &&
            number(hrp, old.hrp, HRP, 0L..4_294_967_295L)
        return if (ok) out else null
    }

    companion object {
        const val NAME = 8
        const val HR = 8 + 0x2C
        const val HRP = 8 + 0x30
        const val ZENNY = 8 + 0x34

        fun read(d: ByteArray): Profile {
            fun u(at: Int) = (Codec.u32(d, at).toLong() and 0xffffffffL).toString()
            return Profile(String(d, NAME, 24, Charsets.UTF_16LE).substringBefore('\u0000'), u(ZENNY), u(HR), u(HRP))
        }
    }
}
