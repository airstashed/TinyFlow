package com.tinyflow.app.asr

import org.json.JSONArray
import org.json.JSONObject

data class TranscriptWord(
    val text: String,
    val start: Double,
    val end: Double,
    val join: Boolean = false
)

data class TranscriptSnapshot(
    val committedText: String,
    val partialText: String,
    val fullText: String,
    val hasEndOfTurn: Boolean = false,
    val isSecondPassReplaced: Boolean = false
)

/**
 * Incrementally assembles TinyASR JSON event arrays into clean display text.
 *
 * Event types emitted by tinyasr_session_push / tinyasr_session_finish:
 * - {"type":"commit","words":[...]}
 * - {"type":"replace","words":[...]}   (emitted on finish when tinypar is active)
 * - {"type":"partial","open":[...],"tail":[...]}
 * - {"type":"eou","at":3.1,"p":0.93}
 */
class TranscriptAssembler {
    private val committedWords = mutableListOf<TranscriptWord>()
    private val partialOpen = mutableListOf<TranscriptWord>()
    private val partialTail = mutableListOf<TranscriptWord>()
    private var lastEouConfirmed = false
    private var replacedBySecondPass = false

    fun reset() {
        committedWords.clear()
        partialOpen.clear()
        partialTail.clear()
        lastEouConfirmed = false
        replacedBySecondPass = false
    }

    fun applyEventsJson(json: String): TranscriptSnapshot {
        val trimmed = json.trim()
        if (trimmed.isEmpty() || trimmed == "[]") {
            return snapshot()
        }

        val events = try {
            JSONArray(trimmed)
        } catch (_: Exception) {
            return snapshot()
        }

        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            when (ev.optString("type")) {
                "commit" -> {
                    val words = parseWords(ev.optJSONArray("words"))
                    committedWords.addAll(words)
                    partialOpen.clear()
                    partialTail.clear()
                }
                "replace" -> {
                    val words = parseWords(ev.optJSONArray("words"))
                    committedWords.clear()
                    committedWords.addAll(words)
                    partialOpen.clear()
                    partialTail.clear()
                    replacedBySecondPass = true
                }
                "partial" -> {
                    partialOpen.clear()
                    partialTail.clear()
                    partialOpen.addAll(parseWords(ev.optJSONArray("open")))
                    partialTail.addAll(parseWords(ev.optJSONArray("tail")))
                }
                "eou" -> {
                    val p = ev.optDouble("p", 0.0)
                    lastEouConfirmed = p > 0.5
                }
            }
        }

        return snapshot()
    }

    fun snapshot(): TranscriptSnapshot {
        val committed = formatWords(committedWords)
        val partialWords = ArrayList<TranscriptWord>(partialOpen.size + partialTail.size)
        partialWords.addAll(partialOpen)
        partialWords.addAll(partialTail)
        val partial = formatWords(partialWords)

        val full = if (committed.isEmpty()) {
            partial
        } else if (partial.isEmpty()) {
            committed
        } else {
            val firstPartial = partialWords.first()
            val needsSpace = !firstPartial.join &&
                !committed.endsWith("\n") &&
                !committed.endsWith(" ") &&
                !startsWithNoSpacePunctuation(firstPartial.text)
            if (needsSpace) "$committed $partial" else "$committed$partial"
        }

        return TranscriptSnapshot(
            committedText = committed,
            partialText = partial,
            fullText = full,
            hasEndOfTurn = lastEouConfirmed,
            isSecondPassReplaced = replacedBySecondPass
        )
    }

    private fun parseWords(arr: JSONArray?): List<TranscriptWord> {
        if (arr == null || arr.length() == 0) return emptyList()
        val list = ArrayList<TranscriptWord>(arr.length())
        for (i in 0 until arr.length()) {
            val obj: JSONObject = arr.optJSONObject(i) ?: continue
            val text = obj.optString("text", "")
            if (text.isEmpty()) continue
            list.add(
                TranscriptWord(
                    text = text,
                    start = obj.optDouble("start", 0.0),
                    end = obj.optDouble("end", 0.0),
                    join = obj.optBoolean("join", false)
                )
            )
        }
        return list
    }

    companion object {
        /**
         * Parses a JSON array of word objects returned by tinyasr_file_next().
         */
        fun parseWordsArrayJson(json: String): List<TranscriptWord> {
            val trimmed = json.trim()
            if (trimmed.isEmpty() || trimmed == "[]") return emptyList()
            return try {
                val arr = JSONArray(trimmed)
                val list = ArrayList<TranscriptWord>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "")
                    if (text.isEmpty()) continue
                    list.add(
                        TranscriptWord(
                            text = text,
                            start = obj.optDouble("start", 0.0),
                            end = obj.optDouble("end", 0.0),
                            join = obj.optBoolean("join", false)
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun formatWords(words: List<TranscriptWord>): String {
            if (words.isEmpty()) return ""
            val sb = StringBuilder()
            for (word in words) {
                val text = word.text
                if (text.isEmpty()) continue
                val isLineBreak = text == "\n" || text == "\n\n"
                if (isLineBreak) {
                    // Trim trailing spaces before paragraph/line break
                    while (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
                        sb.deleteCharAt(sb.length - 1)
                    }
                    sb.append(text)
                    continue
                }
                if (sb.isNotEmpty()) {
                    val lastChar = sb[sb.length - 1]
                    val noSpace = word.join ||
                        lastChar == '\n' ||
                        lastChar == ' ' ||
                        startsWithNoSpacePunctuation(text)
                    if (!noSpace) sb.append(' ')
                }
                sb.append(text)
            }
            return sb.toString().trim()
        }

        private fun startsWithNoSpacePunctuation(text: String): Boolean {
            if (text.isEmpty()) return false
            return when (text[0]) {
                '.', ',', '!', '?', ';', ':', ')', ']', '}', '。', '，', '！', '？', '；', '：' -> true
                else -> false
            }
        }
    }
}
