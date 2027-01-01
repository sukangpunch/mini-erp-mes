package com.minierp.core.document.policy

/**
 * 질문 속 현장 말("히케", "가다", "2호기")을 문서 말("싱크마크", "금형", "eq02")로 넓힌다(DOC-15).
 * 용어집은 한 줄에 `현장 말, 현장 말 => 문서 말, 문서 말` 이고 # 로 시작하는 줄과 빈 줄은 건너뛴다.
 * 흉내(core/db/document-eval/experiments/simulate_hybrid.py 의 expansions)와 같게 맞춰야 흉내의 숫자를 믿을 수 있다.
 */
class FieldWordExpander(glossary: String) {

    private val entries: List<Pair<Regex, List<String>>> = parse(glossary)

    /** 질문에 맞는 문서 말을 용어집 순서로 모으고 N호기의 설비 코드를 뒤에 붙인다. 질문에 이미 있거나 앞서 모은 말은 뺀다. */
    fun expand(query: String): List<String> {
        val terms = mutableListOf<String>()
        entries.filter { (pattern, _) -> pattern.containsMatchIn(query) }
            .forEach { (_, words) -> words.filterTo(terms) { it !in query && it !in terms } }

        EQUIPMENT_NUMBER.findAll(query)
            .map { EQUIPMENT_CODE.format(it.groupValues[1].toInt()) }
            .filterTo(terms) { it !in query && it !in terms }
        return terms
    }

    private fun parse(glossary: String): List<Pair<Regex, List<String>>> {
        val errors = mutableListOf<String>()
        val entries = glossary.lines().mapIndexedNotNull { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith(COMMENT)) return@mapIndexedNotNull null

            val sides = line.split(ARROW)
            val fieldWords = sides.first().splitWords()
            val documentWords = sides.getOrNull(1)?.splitWords().orEmpty()
            if (sides.size != 2 || fieldWords.isEmpty() || documentWords.isEmpty()) {
                errors += "${index + 1}번째 줄: $raw"
                return@mapIndexedNotNull null
            }
            Regex(fieldWords.joinToString("|") { matcherOf(it) }, RegexOption.IGNORE_CASE) to documentWords
        }
        require(errors.isEmpty()) { "용어집은 한 줄에 '현장 말 => 문서 말' 이어야 합니다. ${errors.joinToString(", ")}" }
        return entries
    }

    private fun String.splitWords(): List<String> = split(",").map { it.trim() }.filter { it.isNotEmpty() }

    // 한글 말은 앞이 한글이나 숫자면 다른 낱말의 일부다("동바리", "올라가다", "8쇼트"). 영어 말은 낱말 단위로만 맞춘다
    private fun matcherOf(word: String): String =
        if (HANGUL.containsMatchIn(word)) "(?<![가-힣0-9])${Regex.escape(word)}"
        else "(?<![A-Za-z])${Regex.escape(word)}(?![A-Za-z])"

    companion object {
        private const val COMMENT = "#"
        private const val ARROW = "=>"
        private const val EQUIPMENT_CODE = "eq%02d"
        private val HANGUL = Regex("[가-힣]")

        /** 두 자리까지의 N호기. 123호기처럼 긴 숫자의 꼬리는 설비 번호가 아니다 */
        private val EQUIPMENT_NUMBER = Regex("(?<![0-9])(\\d{1,2})호기")
    }
}
