package com.teckflame.netmeter.core.domain.model.finding

import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * V0.7 step 11g (RISK-060): the fast [sha256Hex] gives exactly the strings of the implementation every finding id,
 * evidence fingerprint, and mark key was made with until step 11f (kept here as [old]), on 10,000 random inputs
 * (seeded; ASCII, any BMP character, surrogate pairs, empty and long strings), also from several threads at once.
 */
class Sha256HexTest {
    private fun old(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun randomText(random: Random): String {
        val length = when (random.nextInt(10)) {
            0 -> 0
            1 -> random.nextInt(1_000, 5_000)
            else -> random.nextInt(1, 80)
        }
        return buildString {
            repeat(length) {
                when (random.nextInt(4)) {
                    0 -> append(random.nextInt(0x20, 0x7f).toChar())
                    1 -> append(random.nextInt(0x80, 0xd800).toChar())
                    2 -> appendCodePoint(random.nextInt(0x10000, 0x10ffff))
                    else -> append("R-0${random.nextInt(1, 10)}|app:test.app.${random.nextInt(1_000)}")
                }
            }
        }
    }

    private fun StringBuilder.appendCodePoint(codePoint: Int) = append(String(Character.toChars(codePoint)))

    @Test
    fun theSameStringsAsBeforeOnTenThousandRandomInputs() {
        val random = Random(SEED)
        repeat(INPUTS) { case ->
            val text = randomText(random)
            assertEquals("seed $SEED, case $case", old(text), sha256Hex(text))
        }
    }

    @Test
    fun knownValues() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256Hex(""))
        assertEquals(old("R-04|app:test.app.notifier"), sha256Hex("R-04|app:test.app.notifier"))
    }

    @Test
    fun theSameStringsFromSeveralThreadsAtOnce() {
        val inputs = List(THREAD_INPUTS) { "R-0${it % 9 + 1}|app:test.app.$it" }
        val expected = inputs.map(::old)
        val pool = Executors.newFixedThreadPool(THREADS)
        try {
            val results = List(THREADS) { pool.submit(Callable { inputs.map(::sha256Hex) }) }.map { it.get() }
            results.forEach { assertEquals(expected, it) }
        } finally {
            pool.shutdown()
        }
    }

    private companion object {
        const val SEED = 20_261_013L
        const val INPUTS = 10_000
        const val THREADS = 8
        const val THREAD_INPUTS = 2_000
    }
}
