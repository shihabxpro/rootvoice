package io.github.shihabxpro.rootvoice.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordTest {

    private val wake = "হেই রুট"

    @Test
    fun `bare wake phrase asks for the next sentence`() {
        assertEquals(WakeWord.Match.OnlyWake, WakeWord.match("হেই রুট।", wake))
    }

    @Test
    fun `wake phrase with a request keeps the request`() {
        val match = WakeWord.match("হেই রুট, টর্চ জ্বালাও", wake)
        assertTrue(match is WakeWord.Match.Command)
        assertEquals("টর্চ জ্বালাও", (match as WakeWord.Match.Command).text)
    }

    @Test
    fun `english spelling is understood`() {
        val match = WakeWord.match("Hey root open YouTube", wake)
        assertTrue(match is WakeWord.Match.Command)
        assertEquals("open YouTube", (match as WakeWord.Match.Command).text)
    }

    @Test
    fun `custom wake word works`() {
        val match = WakeWord.match("ওই রুট, অ্যালার্ম দাও", "ওই রুট")
        assertTrue(match is WakeWord.Match.Command)
    }

    @Test
    fun `plain speech is ignored while waiting for the wake word`() {
        assertEquals(WakeWord.Match.None, WakeWord.match("আজ আবহাওয়া কেমন", wake))
    }
}
