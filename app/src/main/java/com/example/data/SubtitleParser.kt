package com.example.data

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

object SubtitleParser {

    /**
     * Auto-detects `.srt` vs `.lrc` format and parses into timestamped [SubtitleCue] items.
     */
    fun parseSubtitles(content: String): List<SubtitleCue> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()
        return if (trimmed.contains("-->")) {
            parseSrt(trimmed)
        } else if (Regex("""\[\d{1,2}:\d{2}(\.\d{1,3})?]""").containsMatchIn(trimmed)) {
            parseLrc(trimmed)
        } else {
            parseRawLyrics(trimmed)
        }
    }

    fun parseSrt(content: String): List<SubtitleCue> {
        val blocks = content.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
        val timeRegex = Regex(
            """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
        )
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIdx == -1) continue
            val match = timeRegex.find(lines[timeLineIdx]) ?: continue
            val startMs = toMillis(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].padEnd(3, '0').take(3).toLong()
            )
            val endMs = toMillis(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].padEnd(3, '0').take(3).toLong()
            ).coerceAtLeast(startMs + 500L)

            val text = lines.drop(timeLineIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]*>"), "")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(SubtitleCue(startMs, endMs, text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun parseLrc(content: String): List<SubtitleCue> {
        val tagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
        val stamped = mutableListOf<Pair<Long, String>>()
        for (rawLine in content.replace("\r\n", "\n").lines()) {
            val matches = tagRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val lyricText = rawLine.replace(tagRegex, "").trim()
            if (lyricText.isEmpty()) continue
            for (m in matches) {
                val mins = m.groupValues[1].toLong()
                val secs = m.groupValues[2].toLong()
                val fracRaw = m.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> fracRaw.toLong() * 100L
                    2 -> fracRaw.toLong() * 10L
                    else -> fracRaw.take(3).toLong()
                }
                stamped.add((mins * 60_000L + secs * 1000L + millis) to lyricText)
            }
        }
        val sorted = stamped.sortedBy { it.first }
        return sorted.mapIndexed { idx, (startMs, text) ->
            val nextStart = sorted.getOrNull(idx + 1)?.first ?: (startMs + 2800L)
            val endMs = (nextStart - 60L).coerceAtLeast(startMs + 700L)
            SubtitleCue(startMs, endMs, text)
        }
    }

    fun parseRawLyrics(
        rawText: String,
        startAtMs: Long = 0L,
        lineDurationMs: Long = 2200L
    ): List<SubtitleCue> {
        val lines = rawText.replace("\r\n", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        var cursor = startAtMs
        return lines.map { line ->
            val cue = SubtitleCue(cursor, cursor + lineDurationMs, line)
            cursor += lineDurationMs
            cue
        }
    }

    private fun toMillis(h: Long, m: Long, s: Long, ms: Long): Long =
        h * 3_600_000L + m * 60_000L + s * 1000L + ms
}
