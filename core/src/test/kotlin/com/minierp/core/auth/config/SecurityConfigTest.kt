package com.minierp.core.auth.config

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.support.AccessTokenIssuer
import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester

/**
 * 어느 주소가 JWT 를 요구하는지를 실제 보안 필터로 확인한다(AUTH-01).
 * 이번에 막는 것은 /mcp 와 변경안 API 뿐이고, 다른 API 는 웹에 로그인 칸이 생길 때까지 열려 있어야 한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Nested
    @DisplayName("막는 주소")
    inner class Protected {

        @Test
        fun `JWT 없이 mcp 를 부르면 도구에 닿기 전에 401 과 UNAUTHENTICATED 로 거절한다`() {
            // given: 에이전트가 처음 붙을 때 보내는 요청의 모양
            val initialize = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}"""

            // when
            val result = mvc.post().uri("/mcp")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(initialize)
                .exchange()

            // then
            assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
            assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            assertThat(result).headers().containsHeader(HttpHeaders.WWW_AUTHENTICATE)
        }

        @Test
        fun `JWT 없이 변경안 API 를 부르면 401 과 UNAUTHENTICATED 로 거절한다`() {
            // given: 변경안 API 는 #190 에서 만든다. 만들기 전부터 문은 닫혀 있다

            // when
            val list = mvc.get().uri("/api/change-requests").exchange()
            val approve = mvc.post().uri("/api/change-requests/1/approve").exchange()

            // then
            assertThat(list).hasStatus(HttpStatus.UNAUTHORIZED)
            assertThat(list).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            assertThat(approve).hasStatus(HttpStatus.UNAUTHORIZED)
            assertThat(approve).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
        }

        @Test
        fun `유효한 JWT 를 실으면 변경안 API 의 문을 통과한다`() {
            // given: 문을 통과하면 아직 없는 API 라 401 이 아닌 다른 응답이 온다
            val token = accessTokenIssuer.issue(AppUser(1, "planner", "해시", "생산 관리자")).accessToken

            // when
            val result = mvc.get().uri("/api/change-requests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
                .exchange()

            // then
            assertThat(result.response.status).isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
        }

        @Test
        fun `틀린 JWT 를 실어 변경안 API 를 부르면 401 과 UNAUTHENTICATED 로 거절한다`() {
            // given: 서명이 없는 글자
            val stale = "Bearer not.a.valid-token"

            // when
            val result = mvc.get().uri("/api/change-requests").header(HttpHeaders.AUTHORIZATION, stale).exchange()

            // then
            assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
            assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
        }
    }

    @Nested
    @DisplayName("여는 주소")
    inner class Open {

        @Test
        fun `JWT 없이도 다른 API 와 로그인은 부를 수 있다`() {
            // given: 웹에 로그인 칸이 생길 때까지 없이 부른다(AUTH-01)

            // when: 로그인은 본문이 비어 요청의 모양이 틀린 것으로 끝나야 한다
            val items = mvc.get().uri("/api/master/items").exchange()
            val health = mvc.get().uri("/actuator/health").exchange()
            val login = mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange()

            // then
            assertThat(items).hasStatusOk()
            // 시험 환경에는 브로커가 없어 상태 확인은 503 이다. 로그인으로 막히지 않는지만 본다
            assertThat(health.response.status).isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
            assertThat(login).hasStatus(HttpStatus.BAD_REQUEST)
        }

        @Test
        fun `만료되거나 틀린 JWT 를 실어도 여는 주소와 로그인은 그 JWT 를 보지 않고 받는다`() {
            // given: 12시간이 지나 만료된 JWT 를 클라이언트가 계속 싣고 있다. 다시 로그인할 수 있어야 한다
            val stale = "Bearer not.a.valid-token"

            // when
            val items = mvc.get().uri("/api/master/items").header(HttpHeaders.AUTHORIZATION, stale).exchange()
            val login = mvc.post().uri("/api/auth/login")
                .header(HttpHeaders.AUTHORIZATION, stale)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange()

            // then
            assertThat(items).hasStatusOk()
            assertThat(login).hasStatus(HttpStatus.BAD_REQUEST)
        }

        @Test
        fun `JWT 없이 수주를 넣는 POST 도 CSRF 로 막지 않는다`() {
            // given: 세션 쿠키를 쓰지 않으므로 CSRF 검사를 끈다. 켜 두면 웹의 POST 가 모두 403 이 된다

            // when: 본문이 비어 요청의 모양이 틀린 것으로 끝나야 한다
            val result = mvc.post().uri("/api/erp/sales-orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange()

            // then
            assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
        }
    }
}
