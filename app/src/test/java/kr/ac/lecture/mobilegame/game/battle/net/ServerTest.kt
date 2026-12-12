package kr.ac.lecture.mobilegame.game.battle.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerClockTest {
    @Test
    fun parseReadsSecondsAsMillis() {
        assertEquals(1797064481694L, ServerClock.parse("""{"now":1797064481.694}"""))
    }

    @Test
    fun parseRejectsBrokenAnswers() {
        assertNull(ServerClock.parse(""))
        assertNull(ServerClock.parse("<html>502</html>"))
        assertNull(ServerClock.parse("""{"time":1}"""))
        assertNull(ServerClock.parse("""{"now":0}"""))
    }
}

class ExpeditionServerTest {
    @Test
    fun parsesStartAndCheck() {
        assertEquals(1797065398569L, ExpeditionServer.parseStart("""{"now":1797065398569,"startedAt":1797065398569}"""))
        assertNull(ExpeditionServer.parseStart("""{"error":"full"}"""))
        val waiting = ExpeditionServer.parseCheck("""{"ok":false,"now":20,"startedAt":10}""")!!
        assertEquals(false, waiting.ok)
        assertEquals(10L, waiting.startedAt)
        val missing = ExpeditionServer.parseCheck("""{"ok":false,"now":20,"startedAt":null}""")!!
        assertNull(missing.startedAt)
        assertNull(ExpeditionServer.parseCheck("<html>502</html>"))
    }
}
