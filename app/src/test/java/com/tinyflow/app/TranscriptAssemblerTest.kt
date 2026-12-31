package com.tinyflow.app

import com.tinyflow.app.asr.TranscriptAssembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptAssemblerTest {

    @Test
    fun handlesStreamingCommitAndPartial() {
        val assembler = TranscriptAssembler()

        val s1 = assembler.applyEventsJson(
            """[{"type":"partial","open":[{"text":"Hello","start":0.0,"end":0.3}],"tail":[{"text":"world","start":0.3,"end":0.6}]}]"""
        )
        assertEquals("", s1.committedText)
        assertEquals("Hello world", s1.partialText)
        assertEquals("Hello world", s1.fullText)

        val s2 = assembler.applyEventsJson(
            """[{"type":"commit","words":[{"text":"Hello,","start":0.0,"end":0.35}]},{"type":"partial","open":[{"text":"how","start":0.4,"end":0.6}],"tail":[]}]"""
        )
        assertEquals("Hello,", s2.committedText)
        assertEquals("how", s2.partialText)
        assertEquals("Hello, how", s2.fullText)
    }

    @Test
    fun handlesSecondPassReplaceAndParagraphBreaks() {
        val assembler = TranscriptAssembler()
        assembler.applyEventsJson(
            """[{"type":"commit","words":[{"text":"raw","start":0.0,"end":0.2}]}]"""
        )

        val s = assembler.applyEventsJson(
            """[{"type":"replace","words":[{"text":"First","start":0.0,"end":0.2},{"text":"line.","start":0.2,"end":0.4},{"text":"\n\n","start":0.4,"end":0.4,"join":true},{"text":"Second","start":0.5,"end":0.8},{"text":"paragraph.","start":0.8,"end":1.1}]}]"""
        )
        assertTrue(s.isSecondPassReplaced)
        assertEquals("First line.\n\nSecond paragraph.", s.fullText)
    }

    @Test
    fun handlesJoinFlagWithoutSpacesForCjkAndPunctuation() {
        val assembler = TranscriptAssembler()
        val s = assembler.applyEventsJson(
            """[{"type":"commit","words":[{"text":"你","start":0.0,"end":0.1},{"text":"好","start":0.1,"end":0.2,"join":true},{"text":"！","start":0.2,"end":0.3,"join":true}]}]"""
        )
        assertEquals("你好！", s.fullText)
    }

    @Test
    fun parsesFileWordsArrayJson() {
        val words = TranscriptAssembler.parseWordsArrayJson(
            """[{"text":"Meeting","start":0.0,"end":0.4},{"text":"notes.","start":0.45,"end":0.8},{"text":"\n\n","start":0.8,"end":0.8,"join":true},{"text":"Action","start":1.0,"end":1.4},{"text":"items.","start":1.4,"end":1.8}]"""
        )
        assertEquals("Meeting notes.\n\nAction items.", TranscriptAssembler.formatWords(words))
    }
}
