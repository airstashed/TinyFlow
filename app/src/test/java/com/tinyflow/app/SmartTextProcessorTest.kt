package com.tinyflow.app

import com.tinyflow.app.asr.SmartCleanupOptions
import com.tinyflow.app.asr.SmartTextProcessor
import org.junit.Assert.assertEquals
import org.junit.Test

class SmartTextProcessorTest {

    @Test
    fun removesFillersAndFixesSpacing() {
        val raw = "Um, I think, uh, we should erm meet tomorrow."
        val got = SmartTextProcessor.process(raw)
        assertEquals("I think, we should meet tomorrow.", got)
    }

    @Test
    fun appliesSpokenPunctuation() {
        val raw = "hello comma how are you question mark new line i am great exclamation mark"
        val got = SmartTextProcessor.process(raw)
        assertEquals("Hello, how are you?\nI am great!", got)
    }

    @Test
    fun appliesNewParagraph() {
        val raw = "First thought period new paragraph second thought period"
        val got = SmartTextProcessor.process(raw)
        assertEquals("First thought.\n\nSecond thought.", got)
    }

    @Test
    fun appliesTimeAndDaySelfCorrections() {
        val raw = "Let's meet at 4 pm, actually 3 pm on Tuesday, no wait Wednesday."
        val got = SmartTextProcessor.process(raw)
        assertEquals("Let's meet at 3 pm on Wednesday.", got)
    }

    @Test
    fun appliesScratchThat() {
        val raw = "Send the wrong file scratch that send the final report."
        val got = SmartTextProcessor.process(raw)
        assertEquals("Send the final report.", got)
    }

    @Test
    fun removesSimpleStutters() {
        val raw = "I I really like the the result."
        val got = SmartTextProcessor.process(raw)
        assertEquals("I really like the result.", got)
    }

    @Test
    fun respectsDisabledOptions() {
        val raw = "um hello comma world"
        val got = SmartTextProcessor.process(raw, SmartCleanupOptions(enabled = false))
        assertEquals("um hello comma world", got)
    }

    @Test
    fun formatsInlineNumberedLists() {
        val raw = "Going to the store for 1. apples 2. bananas 3. oranges"
        val got = SmartTextProcessor.process(raw)
        assertEquals("Going to the store for:\n1. Apples\n2. Bananas\n3. Oranges", got)
    }

    @Test
    fun formatsSpokenNumberWordLists() {
        val raw = "number one check emails number two call rohit number three ship build"
        val got = SmartTextProcessor.process(raw)
        assertEquals("1. Check emails\n2. Call rohit\n3. Ship build", got)
    }

    @Test
    fun expandsVoiceSnippetsLongestFirst() {
        val opts = SmartCleanupOptions(
            snippets = listOf(
                com.tinyflow.app.asr.VoiceSnippet("my email", "personal@example.com"),
                com.tinyflow.app.asr.VoiceSnippet("my work email", "work@company.com")
            )
        )
        val got = SmartTextProcessor.process("Send to my work email and my email.", opts)
        assertEquals("Send to work@company.com and personal@example.com.", got)
    }

    @Test
    fun formatsSpokenBulletLists() {
        val raw = "Groceries bullet point milk bullet point eggs bullet point bread"
        val got = SmartTextProcessor.process(raw)
        assertEquals("Groceries:\n• Milk\n• Eggs\n• Bread", got)
    }
}
