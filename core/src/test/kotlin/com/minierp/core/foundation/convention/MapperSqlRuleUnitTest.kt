package com.minierp.core.foundation.convention

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.core.io.support.PathMatchingResourcePatternResolver

/**
 * 매퍼 XML 이 SQL 을 쓰는 규칙(mapper-sql.md, code-convention.md 의 "시각")을 지키는지 글자로 검사한다.
 *
 * DB 에 붙지 않고 XML 파일을 읽기만 한다. 글자로 볼 수 있는 규칙만 본다.
 * 조인의 모양, 줄 바꿈, 조회하는 칸과 생성자의 인자가 같은지는 보지 못한다.
 */
class MapperSqlRuleUnitTest {

    @Test
    fun `매퍼 XML 은 쓰지 않기로 한 것을 쓰지 않는다`() {
        // given
        val mappers = findMapperXmls()

        // when: 파일마다 쓰지 않기로 한 것이 나오는 곳을 모은다
        val problems = mappers.flatMap { (name, xml) ->
            FORBIDDEN.filter { (pattern, _) -> pattern.containsMatchIn(xml) }
                .map { (_, reason) -> "$name: $reason" }
        }

        // then
        assertThat(mappers).isNotEmpty()
        assertThat(problems).isEmpty()
    }

    @Test
    fun `번호를 받는 조회는 캐시를 비운다`() {
        // given
        val mappers = findMapperXmls()

        // when: NEXTVAL 을 부르는 문장을 모두 찾아 flushCache 가 켜진 select 인지 본다
        val problems = mappers.flatMap { (name, xml) ->
            STATEMENT.findAll(xml)
                .filter { NEXTVAL.containsMatchIn(it.groupValues[3]) }
                .mapNotNull { statement ->
                    val (tag, attributes) = statement.destructured
                    val id = ID.find(attributes)?.groupValues?.get(1)
                    when {
                        // 넣는 문장 안에서 NEXTVAL 을 부르면 여러 줄을 넣을 때 번호가 기대와 다르게 오른다
                        tag != "select" -> "$name#$id: 번호는 넣는 문장 안에서 받지 않고 조회로 먼저 받는다"
                        // MyBatis 는 한 트랜잭션에서 같은 조회를 다시 부르면 앞의 결과를 돌려준다. 번호가 두 번 같게 나온다
                        !FLUSH_CACHE.containsMatchIn(attributes) -> "$name#$id: 번호를 받는 조회에 flushCache=\"true\" 가 없다"
                        else -> null
                    }
                }
        }

        // then
        assertThat(problems).isEmpty()
    }

    // 파일 이름 → 주석을 뺀 내용. 주석에는 규칙을 설명하느라 쓰지 않기로 한 글자가 나올 수 있다
    private fun findMapperXmls(): List<Pair<String, String>> =
        PathMatchingResourcePatternResolver().getResources("classpath*:mapper/**/*.xml")
            .map { checkNotNull(it.filename) to it.getContentAsString(Charsets.UTF_8).replace(XML_COMMENT, "") }

    companion object {
        private val XML_COMMENT = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
        private val STATEMENT = Regex("<(select|insert|update|delete)\\b([^>]*)>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL)
        private val ID = Regex("\\bid=\"([^\"]+)\"")
        private val FLUSH_CACHE = Regex("\\bflushCache=\"true\"")
        private val NEXTVAL = Regex("\\.NEXTVAL\\b", RegexOption.IGNORE_CASE)

        private val FORBIDDEN = listOf(
            Regex("\\$\\{") to "\${} 를 쓴다. 값은 #{} 로 넣는다",
            Regex("<selectKey\\b") to "<selectKey> 를 쓴다. 번호는 조회로 먼저 받는다",
            Regex("\\bSELECT\\s+\\*", RegexOption.IGNORE_CASE) to "SELECT * 를 쓴다. 칸을 적는다",
            Regex("\\(\\+\\)") to "(+) 조인을 쓴다. JOIN ... ON 으로 쓴다",
            Regex("\\b(SYSTIMESTAMP|SYSDATE|CURRENT_TIMESTAMP|LOCALTIMESTAMP|CURRENT_DATE)\\b", RegexOption.IGNORE_CASE)
                to "DB 의 시계를 읽는다. 시각은 코드가 정해 바인드 변수로 넘긴다",
        )
    }
}
