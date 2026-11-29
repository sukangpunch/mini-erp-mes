package com.minierp.core.foundation.openapi

import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.assertj.MockMvcTester
import java.nio.file.Files
import java.nio.file.Path

/**
 * core 가 실제로 가진 API 의 목록을 저장소의 파일(core/api-paths.txt)과 맞춰 본다.
 *
 * 목록은 사람이 적지 않는다. core 를 띄우면 springdoc 이 컨트롤러를 읽어 내놓는 것(/v3/api-docs)에서 가져온다.
 * 문서 사이트의 "구현 상태" 쪽이 이 파일을 읽어 온톨로지에 적힌 API 중 만들어진 것을 표시한다.
 *
 * API 를 더하거나 빼면 이 테스트가 실패한다. 그때는 아래 명령으로 파일을 다시 만들고 함께 커밋한다.
 *   ./gradlew test --tests '*OpenApiSnapshot*' -DupdateApiPaths=true
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSnapshotTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Test
    fun `core가 가진 API의 목록이 저장소의 파일과 같다`() {
        // given: 따로 준비할 것이 없다

        // when: springdoc 이 내놓은 것에서 "메서드 경로"를 뽑아 정렬한다
        val result = mvc.get().uri("/v3/api-docs").exchange()
        assertThat(result).hasStatusOk()
        val paths: Map<String, Map<String, Any>> = com.jayway.jsonpath.JsonPath.read(result.response.contentAsString, "$.paths")
        val actual = paths
            .flatMap { (path, methods) -> methods.keys.map { "${it.uppercase()} $path" } }
            .sorted()
            .joinToString("\n", postfix = "\n")

        // then
        if (System.getProperty("updateApiPaths") == "true") {
            Files.writeString(SNAPSHOT, actual)
        }
        assertThat(SNAPSHOT).exists()
        assertThat(Files.readString(SNAPSHOT))
            .describedAs("API 가 바뀌었다. -DupdateApiPaths=true 로 core/api-paths.txt 를 다시 만들고 함께 커밋한다")
            .isEqualTo(actual)
    }

    companion object {
        // 테스트는 core/ 에서 돈다
        private val SNAPSHOT: Path = Path.of("api-paths.txt")
    }
}
