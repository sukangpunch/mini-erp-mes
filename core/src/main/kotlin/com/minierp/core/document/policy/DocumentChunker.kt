package com.minierp.core.document.policy

import com.minierp.core.document.dto.internal.DocumentChunkDraftDto
import com.minierp.core.document.dto.internal.DocumentSectionDto

/**
 * 절 하나를 조각 하나로 만든다. 긴 절은 문단 경계에서, 빈 줄 없는 법령 조문은 줄(항) 경계에서 나눈다(DOC-04).
 * 글자 수로 기계적으로 자르지 않는 것은 조문과 절의 뜻이 끊기지 않게 하려는 것이다.
 */
object DocumentChunker {

    /** 한 조각의 최대 글자 수. 숫자는 Claude 가 정했고 평가로 다시 본다 */
    private const val MAX_CHARS = 1500
    private const val PARAGRAPH_BREAK = "\n\n"
    private const val LINE_BREAK = "\n"
    private val PARAGRAPH = Regex("\n\\s*\n")

    fun chunk(
        title: String,
        sections: List<DocumentSectionDto>,
    ): List<DocumentChunkDraftDto> {
        var chunkNo = 0L
        return sections.flatMap { section ->
            val parts = split(section.body)
            parts.mapIndexed { index, content ->
                val label = if (parts.size == 1) section.label else "${section.label} (${index + 1}/${parts.size})"
                // 조각만으로는 어느 문서의 어느 절인지 모르므로 좌표를 만들 때만 앞에 붙인다
                DocumentChunkDraftDto(++chunkNo, label, content, "$title > $label\n$content")
            }
        }
    }

    private fun split(body: String): List<String> {
        if (body.length <= MAX_CHARS) return listOf(body)

        val pieces = body.split(PARAGRAPH).flatMapIndexed { index, paragraph ->
            val lines = if (paragraph.length > MAX_CHARS) paragraph.split(LINE_BREAK) else listOf(paragraph)
            lines.mapIndexed { lineIndex, line -> (if (lineIndex == 0 && index > 0) PARAGRAPH_BREAK else LINE_BREAK) to line }
        }
        return pack(pieces)
    }

    // 넘지 않는 만큼 앞에서부터 묶는다. 한 줄이 넘으면 그 줄은 그대로 한 조각이다
    private fun pack(pieces: List<Pair<String, String>>): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        for ((separator, text) in pieces) {
            if (current.isNotEmpty() && current.length + separator.length + text.length > MAX_CHARS) {
                parts += current.toString()
                current.clear()
            }
            if (current.isNotEmpty()) current.append(separator)
            current.append(text)
        }
        if (current.isNotEmpty()) parts += current.toString()
        return parts
    }
}
