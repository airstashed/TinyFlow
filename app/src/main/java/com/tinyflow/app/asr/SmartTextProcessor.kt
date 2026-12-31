package com.tinyflow.app.asr

data class SmartCleanupOptions(
    val enabled: Boolean = true,
    val removeFillers: Boolean = true,
    val spokenPunctuation: Boolean = true,
    val selfCorrection: Boolean = true,
    val autoCapitalize: Boolean = true
)

/**
 * Wispr Flow–style deterministic post-processor applied on top of TinyASR's
 * native punctuation and capitalization.
 *
 * Designed to be fast, predictable, offline, and safe for everyday dictation.
 */
object SmartTextProcessor {

    private val fillerWordRegex = Regex(
        """(?i)(?:^|(?<=[\s,;:(\[]))(?:um+|uh+|uhm+|umm+|er+|erm+|hmm+|hm+|ah+)(?=$|[\s,.;:!?)\]])[,.]?"""
    )

    private val multiWordFillerRegex = Regex(
        """(?i)(?:^|(?<=[\s,]))(?:you know|sort of like|kind of like)(?=[,]\s|\s+(?:uh|um|er))[,]?"""
    )

    // Simple spoken punctuation commands (English)
    private val spokenCommands: List<Pair<Regex, String>> = listOf(
        Regex("""(?i)\bnew paragraph\b[.,!?]?""") to "\n\n",
        Regex("""(?i)\bnew line\b[.,!?]?""") to "\n",
        Regex("""(?i)[,]?\s*\bquestion mark\b[.,!?]?""") to "?",
        Regex("""(?i)[,]?\s*\bexclamation (?:mark|point)\b[.,!?]?""") to "!",
        Regex("""(?i)[,]?\s*\bfull stop\b[.,!?]?""") to ".",
        Regex("""(?i)[,]?\s*\bperiod\b[.,!?]?""") to ".",
        Regex("""(?i)[,]?\s*\bcomma\b[.,!?]?""") to ",",
        Regex("""(?i)[,]?\s*\bsemicolon\b[.,!?]?""") to ";",
        Regex("""(?i)[,]?\s*\bcolon\b[.,!?]?""") to ":",
        Regex("""(?i)[,]?\s*\bopen parenthesis\b""") to " (",
        Regex("""(?i)\s*\bclose parenthesis\b""") to ")",
    )

    // Self-correction for time/number/value replacements like "at 4 pm, actually 3 pm"
    private val timeCorrectionRegex = Regex(
        """(?i)(\b\d{1,2}(?::\d{2})?\s*(?:am|pm|a\.m\.|p\.m\.)?)\s*[,;.]?\s*(?:actually|no wait|sorry|i mean)\s+(\d{1,2}(?::\d{2})?\s*(?:am|pm|a\.m\.|p\.m\.)?)"""
    )

    // Day-of-week replacement like "on Tuesday, actually Wednesday"
    private val dayCorrectionRegex = Regex(
        """(?i)\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|today|tomorrow|yesterday)\b\s*[,;.]?\s*(?:actually|no wait|sorry|i mean)\s+\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|today|tomorrow|yesterday)\b"""
    )

    // "scratch that" deletes the immediately preceding clause/sentence
    private val scratchThatRegex = Regex(
        """(?i)(?:[^.!?\n]+[,;:]?\s*)\bscratch that\b[.,!?]?"""
    )

    // Repeated word stutter removal ("the the" -> "the", "I I" -> "I")
    private val stutterRegex = Regex(
        """(?i)\b([a-z]{1,12})\s+\1\b"""
    )

    fun process(raw: String, options: SmartCleanupOptions = SmartCleanupOptions()): String {
        if (!options.enabled || raw.isBlank()) return raw.trim()

        var text = raw.trim()

        if (options.selfCorrection) {
            text = applySelfCorrections(text)
        }

        if (options.spokenPunctuation) {
            text = applySpokenPunctuation(text)
        }

        if (options.removeFillers) {
            text = removeFillers(text)
        }

        text = normalizeWhitespaceAndPunctuation(text)

        if (options.autoCapitalize) {
            text = fixCapitalization(text)
        }

        return text.trim()
    }

    private fun applySelfCorrections(input: String): String {
        var text = input
        // Handle "scratch that" iteratively
        repeat(3) {
            val next = scratchThatRegex.replace(text, "")
            if (next == text) return@repeat
            text = next
        }
        text = timeCorrectionRegex.replace(text) { m -> m.groupValues[2] }
        text = dayCorrectionRegex.replace(text) { m -> m.groupValues[2] }
        return text
    }

    private fun applySpokenPunctuation(input: String): String {
        var text = input
        for ((regex, replacement) in spokenCommands) {
            text = regex.replace(text, replacement)
        }
        return text
    }

    private fun removeFillers(input: String): String {
        var text = input
        text = multiWordFillerRegex.replace(text, "")
        text = fillerWordRegex.replace(text, "")
        text = stutterRegex.replace(text) { m -> m.groupValues[1] }
        return text
    }

    private fun normalizeWhitespaceAndPunctuation(input: String): String {
        var text = input
        // Collapse horizontal spaces (preserve newlines)
        text = text.replace(Regex("""[ \t]{2,}"""), " ")
        // Remove space before punctuation
        text = text.replace(Regex("""[ \t]+([.,!?;:])"""), "$1")
        // Ensure space after punctuation when followed by a word character
        text = text.replace(Regex("""([.,!?;:])([A-Za-z0-9])"""), "$1 $2")
        // Collapse duplicate commas/periods produced by removals
        text = text.replace(Regex(""",{2,}"""), ",")
        text = text.replace(Regex("""\s*,\s*([.!?])"""), "$1")
        // Clean lines around newlines
        text = text.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
        // Max 2 consecutive newlines
        text = text.replace(Regex("""\n{3,}"""), "\n\n")
        // Strip leading stray comma/period/space left after filler removal
        text = text.replace(Regex("""^[,;:\s]+"""), "")
        // Clean leading punctuation right after a newline (without collapsing \n\n)
        text = text.replace(Regex("""\n[,;: \t]+"""), "\n")
        // Ensure trailing space inside parens is clean
        text = text.replace(Regex("""\(\s+"""), "(")
        text = text.replace(Regex("""\s+\)"""), ")")
        return text
    }

    private fun fixCapitalization(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input)
        var capitalizeNext = true
        for (i in sb.indices) {
            val ch = sb[i]
            if (capitalizeNext && ch.isLetter()) {
                sb.setCharAt(i, ch.uppercaseChar())
                capitalizeNext = false
            } else if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') {
                capitalizeNext = true
            } else if (!ch.isWhitespace() && ch != '"' && ch != '\'' && ch != '(') {
                capitalizeNext = false
            }
        }
        // Fix standalone lowercase "i"
        return sb.toString().replace(Regex("""(?<=^|[\s(\["'])i(?=$|[\s.,!?;:)'"])"""), "I")
    }
}
