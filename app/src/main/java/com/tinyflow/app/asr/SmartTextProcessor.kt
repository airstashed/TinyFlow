package com.tinyflow.app.asr

data class VoiceSnippet(
    val trigger: String,
    val expansion: String
)

data class SmartCleanupOptions(
    val enabled: Boolean = true,
    val removeFillers: Boolean = true,
    val spokenPunctuation: Boolean = true,
    val selfCorrection: Boolean = true,
    val formatLists: Boolean = true,
    val autoCapitalize: Boolean = true,
    val snippets: List<VoiceSnippet> = emptyList()
)

/**
 * Wispr Flow–style deterministic post-processor applied on top of TinyASR's
 * native punctuation and capitalization.
 *
 * Includes filler removal, spoken punctuation, self-correction rules,
 * auto-formatted numbered lists, and custom voice snippet expansions.
 */
object SmartTextProcessor {

    private val fillerWordRegex = Regex(
        """(?i)(?:^|(?<=[\s,;:(\[]))(?:um+|uh+|uhm+|umm+|er+|erm+|hmm+|hm+|ah+)(?=$|[\s,.;:!?)\]])[,.]?"""
    )

    private val multiWordFillerRegex = Regex(
        """(?i)(?:^|(?<=[\s,]))(?:you know|sort of like|kind of like)(?=[,]\s|\s+(?:uh|um|er))[,]?"""
    )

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
        Regex("""(?i)\s*\bclose parenthesis\b""") to ")"
    )

    private val timeCorrectionRegex = Regex(
        """(?i)(\b\d{1,2}(?::\d{2})?\s*(?:am|pm|a\.m\.|p\.m\.)?)\s*[,;.]?\s*(?:actually|no wait|sorry|i mean)\s+(\d{1,2}(?::\d{2})?\s*(?:am|pm|a\.m\.|p\.m\.)?)"""
    )

    private val dayCorrectionRegex = Regex(
        """(?i)\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|today|tomorrow|yesterday)\b\s*[,;.]?\s*(?:actually|no wait|sorry|i mean)\s+\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|today|tomorrow|yesterday)\b"""
    )

    private val scratchThatRegex = Regex(
        """(?i)(?:[^.!?\n]+[,;:]?\s*)\bscratch that\b[.,!?]?"""
    )

    private val stutterRegex = Regex(
        """(?i)\b([a-z]{1,12})\s+\1\b"""
    )

    private val spokenWordNumbers = mapOf(
        "one" to 1,
        "two" to 2,
        "three" to 3,
        "four" to 4,
        "five" to 5,
        "six" to 6,
        "seven" to 7,
        "eight" to 8,
        "nine" to 9
    )

    private val numberWordPrefixRegex = Regex(
        """(?i)\bnumber\s+(one|two|three|four|five|six|seven|eight|nine)\b[,.:)]?"""
    )

    // Matches inline "1. ... 2. ..." or "1) ... 2) ..." sequences
    private val inlineListMarkerRegex = Regex("""(?<!\S)(\d)[.)]\s+""")

    // Matches spoken "bullet point ..." or "bullet ..." markers
    private val bulletMarkerRegex = Regex("""(?i)\bbullet(?:\s+point)?\b[,.:]?\s+""")

    fun process(raw: String, options: SmartCleanupOptions = SmartCleanupOptions()): String {
        if (raw.isBlank()) return raw.trim()

        var text = raw.trim()

        if (options.enabled) {
            if (options.selfCorrection) {
                text = applySelfCorrections(text)
            }

            if (options.spokenPunctuation) {
                text = applySpokenPunctuation(text)
            }

            if (options.removeFillers) {
                text = removeFillers(text)
            }

            if (options.formatLists) {
                text = formatBulletLists(text)
                text = formatNumberedLists(text)
            }

            text = normalizeWhitespaceAndPunctuation(text)

            if (options.autoCapitalize) {
                text = fixCapitalization(text)
            }
        }

        // Apply custom voice snippets after cleanup so triggers match cleanly
        if (options.snippets.isNotEmpty()) {
            text = applySnippets(text, options.snippets)
        }

        return text.trim()
    }

    private fun applySelfCorrections(input: String): String {
        var text = input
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

    /**
     * Converts spoken bullet lists like:
     * "Groceries bullet point milk bullet point eggs bullet point bread"
     * into clean multiline bullets.
     */
    private fun formatBulletLists(input: String): String {
        val markers = bulletMarkerRegex.findAll(input).toList()
        if (markers.size < 2) return input

        val sb = StringBuilder()
        val lead = input.substring(0, markers[0].range.first).trim().trimEnd(',', ';', '.')
        if (lead.isNotEmpty()) {
            sb.append(if (lead.endsWith(":")) lead else "$lead:")
            sb.append('\n')
        }
        for (i in markers.indices) {
            val start = markers[i].range.last + 1
            val end = if (i + 1 < markers.size) markers[i + 1].range.first else input.length
            val item = input.substring(start, end).trim().trimEnd(',', ';', '.')
            if (item.isEmpty()) continue
            if (i > 0) sb.append('\n')
            val cap = item.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            sb.append("• $cap")
        }
        return sb.toString()
    }

    /**
     * Converts spoken inline numbered lists like:
     * "Going to the store for 1. Apples 2. Bananas 3. Oranges"
     * or "number one apples number two bananas number three oranges"
     * into clean multiline numbered lists.
     */
    private fun formatNumberedLists(input: String): String {
        // Normalize "number one ..." -> "1. ..." only when >= 2 markers appear
        val spokenMatches = numberWordPrefixRegex.findAll(input).toList()
        var working = if (spokenMatches.size >= 2) {
            val nums = spokenMatches.mapNotNull { spokenWordNumbers[it.groupValues[1].lowercase()] }
            if (nums.size >= 2 && nums[0] == 1 && nums[1] == 2) {
                numberWordPrefixRegex.replace(input) { m ->
                    val n = spokenWordNumbers[m.groupValues[1].lowercase()] ?: return@replace m.value
                    "$n. "
                }
            } else input
        } else {
            input
        }

        val markers = inlineListMarkerRegex.findAll(working).toList()
        if (markers.size < 2) return input

        // Require sequential numbering starting from 1 (1, 2, ...)
        val numbers = markers.mapNotNull { it.groupValues[1].toIntOrNull() }
        if (numbers.size < 2 || numbers[0] != 1 || numbers[1] != 2) return input

        val sb = StringBuilder()
        val lead = working.substring(0, markers[0].range.first).trim().trimEnd(',', ';', '.')
        if (lead.isNotEmpty()) {
            sb.append(if (lead.endsWith(":")) lead else "$lead:")
            sb.append('\n')
        }

        for (i in markers.indices) {
            val marker = markers[i]
            val itemStart = marker.range.last + 1
            val itemEnd = if (i + 1 < markers.size) markers[i + 1].range.first else working.length
            val itemText = working.substring(itemStart, itemEnd).trim().trimEnd(',', ';', '.')
            if (itemText.isEmpty()) continue
            if (i > 0) sb.append('\n')
            val num = marker.groupValues[1]
            val capItem = itemText.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            sb.append("$num. $capItem")
        }

        return sb.toString()
    }

    private fun applySnippets(input: String, snippets: List<VoiceSnippet>): String {
        var text = input
        val sorted = snippets
            .filter { it.trigger.isNotBlank() && it.expansion.isNotEmpty() }
            .sortedByDescending { it.trigger.length }

        for (snippet in sorted) {
            val escaped = Regex.escape(snippet.trigger.trim())
            val pattern = Regex("""(?i)(?<![A-Za-z0-9])$escaped(?![A-Za-z0-9])""")
            text = pattern.replace(text, Regex.escapeReplacement(snippet.expansion))
        }
        return text
    }

    private fun normalizeWhitespaceAndPunctuation(input: String): String {
        var text = input
        text = text.replace(Regex("""[ \t]{2,}"""), " ")
        text = text.replace(Regex("""[ \t]+([.,!?;:])"""), "$1")
        text = text.replace(Regex("""([.,!?;:])([A-Za-z0-9])"""), "$1 $2")
        text = text.replace(Regex(""",{2,}"""), ",")
        text = text.replace(Regex("""\s*,\s*([.!?])"""), "$1")
        text = text.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
        text = text.replace(Regex("""\n{3,}"""), "\n\n")
        text = text.replace(Regex("""^[,;:\s]+"""), "")
        text = text.replace(Regex("""\n[,;: \t]+"""), "\n")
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
        return sb.toString().replace(Regex("""(?<=^|[\s(\["'])i(?=$|[\s.,!?;:)'"])"""), "I")
    }
}
