package io.github.shihabxpro.rootvoice.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActionParserTest {

    @Test
    fun `plain json is read`() {
        val reply = ActionParser.parse(
            """{"say":"টর্চ জ্বালাচ্ছি","action":{"name":"torch","args":{"on":true}}}""",
        )
        assertEquals("টর্চ জ্বালাচ্ছি", reply.say)
        assertEquals("torch", reply.action?.name)
        assertEquals(true, reply.action?.bool("on"))
    }

    @Test
    fun `fenced json is read`() {
        val reply = ActionParser.parse(
            "```json\n{\"say\":\"খুলছি\",\"action\":{\"name\":\"open_app\",\"args\":{\"query\":\"YouTube\"}}}\n```",
        )
        assertEquals("open_app", reply.action?.name)
        assertEquals("YouTube", reply.action?.string("query"))
    }

    @Test
    fun `action can be null`() {
        val reply = ActionParser.parse("""{"say":"আজ সোমবার","action":null}""")
        assertEquals("আজ সোমবার", reply.say)
        assertNull(reply.action)
    }

    @Test
    fun `prose before json does not break parsing`() {
        val reply = ActionParser.parse(
            """নিশ্চয়ই। {"say":"টাইমার দিলাম","action":{"name":"timer","args":{"minutes":5}}}""",
        )
        assertEquals("টাইমার দিলাম", reply.say)
        assertEquals(5, reply.action?.int("minutes"))
    }

    @Test
    fun `a non json answer stays speakable`() {
        val reply = ActionParser.parse("**হ্যালো!** আমি রুটভয়েস।")
        assertEquals("হ্যালো! আমি রুটভয়েস।", reply.say)
        assertNull(reply.action)
    }

    @Test
    fun `action without args works`() {
        val reply = ActionParser.parse("""{"say":"ব্যাক","action":{"name":"back"}}""")
        assertEquals("back", reply.action?.name)
    }

    @Test
    fun `the old response key is still spoken`() {
        // A stored 1.x prompt can still make the model answer in the old shape;
        // that should at least read well instead of reciting braces.
        val reply = ActionParser.parse(
            """{"response":"টর্চ জ্বালানোর কমান্ড দিচ্ছি","command":"svc torch on"}""",
        )
        assertEquals("টর্চ জ্বালানোর কমান্ড দিচ্ছি", reply.say)
        assertNull(reply.action)
    }
}
