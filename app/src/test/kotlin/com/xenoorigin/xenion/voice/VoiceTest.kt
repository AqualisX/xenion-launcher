package com.xenoorigin.xenion.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phones finding each other for a voice call, over a lobby mailbox, with a pretend network. */
class VoiceTest {
    private var clock = 0L
    private var ids = 0
    /** Notes under way: to, from, body. */
    private val post = ArrayDeque<Triple<String, String, String>>()
    /** Whether phones reach each other. */
    private var reach = true

    private inner class Line(val state: (Boolean) -> Unit) : Calls.Link {
        var other: Line? = null; var mic = false; var heard = true; var closed = false
        override var loud = false
        override fun answered(sdp: String) { val o = lines[sdp.removePrefix("answer-").toInt()]; other = o; o.other = this; if (reach) { state(true); o.state(true) } }
        override fun mic(on: Boolean) { mic = on }
        override fun heard(on: Boolean) { heard = on }
        override fun close() { closed = true }
    }
    private val lines = ArrayList<Line>()
    private inner class Phone(val me: String) : Calls {
        val mine = ArrayList<Line>()
        val voice = Voice({ me }, this, { to, body -> post += Triple(to, me, body) }, { clock }, { "s${ids++}" })
        override fun start(offer: String?, ready: (String) -> Unit, state: (Boolean) -> Unit): Calls.Link {
            val l = Line(state); lines += l; mine += l
            ready(if (offer == null) "offer-${lines.size - 1}" else "answer-${lines.size - 1}")
            return l
        }
        override fun end() {}
        val live get() = mine.filter { !it.closed }
        fun at(id: String) = voice.people.first { it.id == id }.at
    }
    private fun deliver(vararg phones: Phone) { var n = 0; while (post.isNotEmpty()) { check(n++ < 200) { "never quiet" }; val (to, from, body) = post.removeFirst(); phones.firstOrNull { it.me == to }?.voice?.receive(from, body) } }
    private fun room(vararg p: Phone) = p.forEach { x -> x.voice.who(p.filter { it !== x }.associate { it.me to "N${it.me}" }) }

    @Test fun twoPhonesConnectWhoeverJoinsFirst() {
        for (first in 0..1) {
            val a = Phone("a"); val b = Phone("b"); room(a, b)
            val both = if (first == 0) listOf(a, b) else listOf(b, a)
            both[0].voice.join(); deliver(a, b); assertEquals(Voice.At.OUT, both[0].at(both[1].me))
            both[1].voice.join(); deliver(a, b)
            assertEquals(Voice.At.ON, a.at("b")); assertEquals(Voice.At.ON, b.at("a"))
            assertEquals(1, a.live.size); assertEquals(1, b.live.size)
        }
    }

    @Test fun bothAtOnceMakeOneCall() {
        val a = Phone("a"); val b = Phone("b"); room(a, b)
        a.voice.join(); b.voice.join(); deliver(a, b)
        assertEquals(Voice.At.ON, a.at("b")); assertEquals(Voice.At.ON, b.at("a")); assertEquals(1, a.live.size); assertEquals(1, b.live.size)
    }

    @Test fun fourPhonesAllHearEachOther() {
        val p = listOf("a", "b", "c", "d").map(::Phone).toTypedArray(); room(*p)
        p.forEach { it.voice.join(); deliver(*p) }
        for (x in p) { assertEquals(3, x.live.size); assertTrue(x.voice.people.all { it.at == Voice.At.ON }) }
    }

    @Test fun nobodyIsCalledWithoutJoiningAndTheMicStartsShut() {
        val a = Phone("a"); val b = Phone("b"); room(a, b)
        a.voice.join(); deliver(a, b)
        assertTrue(b.mine.isEmpty()); assertFalse(b.voice.on); b.voice.mic(true); assertFalse(b.voice.mic)
        b.voice.join(); deliver(a, b)
        assertFalse(a.voice.mic); assertFalse(a.live[0].mic)
        a.voice.mic(true); assertTrue(a.live[0].mic); assertFalse(b.live[0].mic)
        a.voice.leave(); assertFalse(a.voice.mic); assertTrue(a.live.isEmpty())
        deliver(a, b); assertEquals(Voice.At.OUT, b.at("a")); assertTrue(b.live.isEmpty())
    }

    @Test fun muteLastsThroughANewCall() {
        val a = Phone("a"); val b = Phone("b"); room(a, b); a.voice.join(); b.voice.join(); deliver(a, b)
        a.voice.mute("b", true); assertFalse(a.live[0].heard); assertTrue(b.live[0].heard); assertTrue(a.voice.people[0].muted)
        b.voice.leave(); deliver(a, b); b.voice.join(); deliver(a, b)
        assertEquals(Voice.At.ON, a.at("b")); assertFalse(a.live[0].heard)
    }

    /** The game is another process: it starts afresh and reads the old notes again. */
    @Test fun theGameTakesOverFromTheLauncherAlthoughOldNotesComeAgain() {
        for ((one, two) in listOf("a" to "b", "b" to "a")) {
            val a = Phone(one); val b = Phone(two); room(a, b); a.voice.join(); b.voice.join()
            val old = ArrayList<Triple<String, String, String>>()
            while (post.isNotEmpty()) { val n = post.removeFirst(); if (n.first == one) old += n; (if (n.first == one) a else b).voice.receive(n.second, n.third) }
            a.voice.leave(); deliver(a, b)
            val game = Phone(one); game.voice.who(mapOf(two to "N")); game.voice.join()
            old.forEach { game.voice.receive(it.second, it.third) }
            deliver(game, b)
            assertEquals(Voice.At.ON, game.at(two)); assertEquals(Voice.At.ON, b.at(one)); assertEquals(1, b.live.size); assertEquals(1, game.live.size)
        }
    }

    @Test fun lostNotesAreSentAgain() {
        val a = Phone("a"); val b = Phone("b"); room(a, b); a.voice.join(); b.voice.join()
        post.clear()
        repeat(40) { clock += 2_000; a.voice.tick(); b.voice.tick(); deliver(a, b) }
        assertEquals(Voice.At.ON, a.at("b")); assertEquals(Voice.At.ON, b.at("a"))
    }

    @Test fun aNetworkThatNeverConnectsEndsAsFailedAndCanBeTriedAgain() {
        reach = false
        val a = Phone("a"); val b = Phone("b"); room(a, b); a.voice.join(); b.voice.join(); deliver(a, b)
        assertEquals(Voice.At.CONNECTING, a.at("b"))
        repeat(200) { clock += 2_000; a.voice.tick(); b.voice.tick(); deliver(a, b) }
        assertEquals(Voice.At.FAILED, a.at("b")); assertEquals(Voice.At.FAILED, b.at("a")); assertTrue(a.live.isEmpty())
        assertTrue("too many tries: ${lines.size}", lines.size < 40)
        reach = true; a.voice.leave(); b.voice.leave(); a.voice.join(); b.voice.join(); deliver(a, b)
        assertEquals(Voice.At.ON, a.at("b"))
    }

    @Test fun aDroppedCallComesBack() {
        val a = Phone("a"); val b = Phone("b"); room(a, b); a.voice.join(); b.voice.join(); deliver(a, b)
        a.live[0].state(false); deliver(a, b); assertEquals(Voice.At.ON, a.at("b"))
        b.live[0].state(false); deliver(a, b); assertEquals(Voice.At.ON, b.at("a")); assertEquals(1, a.live.size); assertEquals(1, b.live.size)
    }

    @Test fun someoneWhoLeavesTheLobbyIsHungUpAndBeingAloneEndsIt() {
        val a = Phone("a"); val b = Phone("b"); room(a, b); a.voice.join(); b.voice.join(); deliver(a, b)
        a.voice.who(emptyMap()); assertTrue(a.live.isEmpty()); assertFalse(a.voice.on)
    }

    @Test fun notesFromStrangersAndNonsenseAreLeftAlone() {
        val a = Phone("a"); room(a); a.voice.who(mapOf("b" to "B")); a.voice.join(); post.clear()
        a.voice.receive("z", CallNote("hi", "s", null, null).text())
        for (s in listOf("", "{", "[]", "{\"k\":\"hi\"}", "{\"k\":\"offer\",\"s\":\"x\",\"t\":\"y\"}", "{\"k\":\"boo\",\"s\":\"x\"}")) a.voice.receive("b", s)
        assertTrue(a.mine.isEmpty())
    }

    @Test fun onlyAnAudioCallIsTaken() {
        val ok = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:0\r\n"
        assertTrue(CallNote.audioOnly(ok))
        assertFalse(CallNote.audioOnly("v=0\r\n")); assertFalse(CallNote.audioOnly(ok + "m=video 9 X 96\r\n"))
        assertFalse(CallNote.audioOnly(ok + "m=application 9 X y\r\n")); assertFalse(CallNote.audioOnly(ok + "a".repeat(20_000)))
        val n = CallNote("offer", "s1", "s2", ok); assertEquals(n, CallNote.of(n.text())); assertNull(CallNote.of("no"))
    }
}
