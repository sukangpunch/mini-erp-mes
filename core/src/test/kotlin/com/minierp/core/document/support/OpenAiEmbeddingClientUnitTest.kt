package com.minierp.core.document.support

import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.global.exception.BusinessException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod.POST
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.test.web.client.ExpectedCount.once
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient

/** mlxcel 같은 OpenAI 호환 임베딩 서버를 부르는 클라이언트. 서버는 MockRestServiceServer 로 바꾼다. */
class OpenAiEmbeddingClientUnitTest {

    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = OpenAiEmbeddingClient(builder, BASE_URL, MODEL, BATCH_SIZE)

    @Nested
    @DisplayName("embed - 글마다 좌표를 받는다")
    inner class Embed {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `묶음 크기만큼 나눠 보내고 답의 index 순서로 돌려준다`() {
                // given: 묶음은 둘이라 셋을 두 번에 보낸다. 서버는 index 를 거꾸로 줄 수 있다
                server.expect(once(), requestTo("$BASE_URL/v1/embeddings")).andExpect(method(POST))
                    .andExpect(content().json("""{"model":"$MODEL","input":["가","나"]}"""))
                    .andRespond(withSuccess("""{"data":[{"index":1,"embedding":[0.3,0.4]},{"index":0,"embedding":[0.1,0.2]}]}""", APPLICATION_JSON))
                server.expect(once(), requestTo("$BASE_URL/v1/embeddings"))
                    .andExpect(content().json("""{"model":"$MODEL","input":["다"]}"""))
                    .andRespond(withSuccess("""{"data":[{"index":0,"embedding":[0.5,0.6]}]}""", APPLICATION_JSON))

                // when
                val vectors = client.embed(listOf("가", "나", "다"))

                // then
                assertThat(vectors.map { it.toList() }).containsExactly(listOf(0.1f, 0.2f), listOf(0.3f, 0.4f), listOf(0.5f, 0.6f))
                assertThat(client.model).isEqualTo(MODEL)
                server.verify()
            }

            @Test
            fun `보낼 글이 없으면 서버를 부르지 않는다`() {
                // given: 기대한 요청이 없다

                // when
                val vectors = client.embed(emptyList())

                // then
                assertThat(vectors).isEmpty()
                server.verify()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `서버가 오류를 돌려주면 임베딩 서버에 닿지 못한 오류다`() {
                // given
                server.expect(requestTo("$BASE_URL/v1/embeddings")).andRespond(withServerError())

                // when & then
                assertThatThrownBy { client.embed(listOf("가")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(EMBEDDING_UNAVAILABLE) }
            }

            @Test
            fun `서버가 보낸 글보다 적은 좌표를 주면 임베딩 서버에 닿지 못한 오류다`() {
                // given
                server.expect(requestTo("$BASE_URL/v1/embeddings"))
                    .andRespond(withSuccess("""{"data":[{"index":0,"embedding":[0.1]}]}""", APPLICATION_JSON))

                // when & then
                assertThatThrownBy { client.embed(listOf("가", "나")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(EMBEDDING_UNAVAILABLE) }
            }
        }
    }

    companion object {
        private const val BASE_URL = "http://embedding.test"
        private const val MODEL = "bge-m3"
        private const val BATCH_SIZE = 2
    }
}
