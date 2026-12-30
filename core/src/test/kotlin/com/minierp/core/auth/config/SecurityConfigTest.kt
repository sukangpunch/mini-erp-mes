package com.minierp.core.auth.config

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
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
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.test.web.servlet.assertj.MockMvcTester
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Duration
import java.time.Instant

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

    @Autowired
    lateinit var jwtPublicKey: RSAPublicKey

    @Autowired
    lateinit var jwtPrivateKey: RSAPrivateKey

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
        fun `사람용 JWT 를 실으면 변경안 API 의 문을 통과한다`() {
            // given: 문을 통과하면 401 도 403 도 아닌 다른 응답이 온다
            val token = accessTokenIssuer.issue(PLANNER).accessToken

            // when
            val result = mvc.get().uri("/api/change-requests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
                .exchange()

            // then
            assertThat(result.response.status).isNotIn(HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value())
        }

        @Test
        fun `에이전트용 JWT 로 변경안을 읽거나 승인하거나 거절하면 403 과 TOKEN_NOT_ALLOWED 로 거절한다`() {
            // given: 에이전트가 사람 없이 승인하지 못하게 한다(APV-07, AUTH-08)
            val token = "Bearer ${accessTokenIssuer.issueForAgent(PLANNER).accessToken}"

            // when
            val list = mvc.get().uri("/api/change-requests").header(HttpHeaders.AUTHORIZATION, token).exchange()
            val approve = mvc.post().uri("/api/change-requests/1/approve").header(HttpHeaders.AUTHORIZATION, token).exchange()
            val reject = mvc.post().uri("/api/change-requests/1/reject").header(HttpHeaders.AUTHORIZATION, token).exchange()

            // then
            listOf(list, approve, reject).forEach {
                assertThat(it).hasStatus(HttpStatus.FORBIDDEN)
                assertThat(it).bodyJson().extractingPath("$.code").isEqualTo("TOKEN_NOT_ALLOWED")
            }
        }

        @Test
        fun `에이전트용 JWT 를 실으면 mcp 의 문을 통과한다`() {
            // given: 에이전트가 처음 붙을 때 보내는 요청의 모양
            val token = accessTokenIssuer.issueForAgent(PLANNER).accessToken

            // when
            val result = mcpInitialize(token)

            // then
            assertThat(result.response.status).isNotIn(HttpStatus.UNAUTHORIZED.value(), HttpStatus.FORBIDDEN.value())
        }

        @Test
        fun `사람용 JWT 로 mcp 를 부르면 도구에 닿기 전에 403 과 TOKEN_NOT_ALLOWED 로 거절한다`() {
            // given: 사람용 JWT 를 에이전트에게 잘못 넘기면 첫 호출에서 드러난다(AUTH-08)
            val token = accessTokenIssuer.issue(PLANNER).accessToken

            // when
            val result = mcpInitialize(token)

            // then
            assertThat(result).hasStatus(HttpStatus.FORBIDDEN)
            assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("TOKEN_NOT_ALLOWED")
        }

        @Test
        fun `scope 가 없는 옛 JWT 는 어느 막는 주소도 통과하지 못하고 403 과 TOKEN_NOT_ALLOWED 다`() {
            // given: #202 전에 받은 JWT 의 모양. 다시 로그인하면 된다("묻지 않고 정한 것"의 AUTH-07)
            val token = legacyToken()

            // when
            val changes = mvc.get().uri("/api/change-requests").header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()
            val mcp = mcpInitialize(token)
            val me = mvc.get().uri("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()

            // then
            listOf(changes, mcp, me).forEach {
                assertThat(it).hasStatus(HttpStatus.FORBIDDEN)
                assertThat(it).bodyJson().extractingPath("$.code").isEqualTo("TOKEN_NOT_ALLOWED")
            }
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

    private fun mcpInitialize(token: String) = mvc.post().uri("/mcp")
        .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
        .content(INITIALIZE)
        .exchange()

    /** core 의 서명 키로 서명했지만 scope 가 없는 JWT. #202 전의 발급기가 만들던 모양이다 */
    private fun legacyToken(): String {
        val encoder = NimbusJwtEncoder(ImmutableJWKSet(JWKSet(RSAKey.Builder(jwtPublicKey).privateKey(jwtPrivateKey).build())))
        val now = Instant.now()
        val claims = JwtClaimsSet.builder()
            .issuer(AccessTokenIssuer.ISSUER)
            .subject(PLANNER.userId.toString())
            .issuedAt(now)
            .expiresAt(now.plus(Duration.ofHours(1)))
            .build()
        val header = JwsHeader.with(SignatureAlgorithm.RS256).build()
        return encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }

    companion object {
        private val PLANNER = AppUser(1, "planner", "해시", "생산 관리자")
        private const val INITIALIZE = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}"""
    }
}
