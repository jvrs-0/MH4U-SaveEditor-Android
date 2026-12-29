package io.github.jvrs0.mh4u

import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class CodecTest {
    // SHA-256 hasil encrypt() versi web untuk data sintetis yang sama
    private val expected = listOf(
        "2e29d31622df7edf186ee40466c6d658714c9e6fec362b8d45803fbac4366ffa",
        "6feec37d4b38805758051ad796741cbffbc5c4281874588039de7f4e8f443329",
        "fde25780adaca3e9b270da7850ded71f40199e0a248ad342e36959ffce9ec6d3",
        "a0df507b18cebfd0efd27fe0057a7b7bf0a0ac502b2ef6773b2de2427668f458")

    @Test
    fun sameBytesAsWebVersion() {
        val data = ByteArray(Codec.SIZE) { if (it < 8) 0 else (it % 251).toByte() }
        expected.forEachIndexed { mode, hash ->
            val out = Codec.encrypt(Codec.of(data, mode, 0x1234))
            assertEquals(hash, MessageDigest.getInstance("SHA-256").digest(out).joinToString("") { "%02x".format(it) })
            val back = Codec.decrypt(out)!!
            assertArrayEquals(out, Codec.encrypt(back))
        }
    }
}
