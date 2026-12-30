package com.minierp.core.auth.controller

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.auth.service.AuthService
import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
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
import org.springframework.test.web.servlet.assertj.MvcTestResult
import org.springframework.transaction.annotation.Transactional
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Clock
import java.time.Duration

/**
 * 로그인과 내 정보 API 를 실제 Oracle 과 실제 보안 필터로 확인한다(APV-08, AUTH-01~AUTH-05).
 * 테스트가 넣은 사용자는 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var authService: AuthService

    @Autowired
    lateinit var appUserMapper: AppUserMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var jwtPublicKey: RSAPublicKey

    @Autowired
    lateinit var jwtPrivateKey: RSAPrivateKey

    @BeforeEach
    fun `사용자 하나를 넣는다`() {
        authService.createUserIfMissing(LOGIN_ID, PASSWORD, "생산 관리자")
    }

    @Nested
    @DisplayName("POST /api/auth/login - 로그인하고 JWT 를 받는다")
    inner class Login {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `아이디와 비밀번호가 맞으면 JWT 를 받고 그 JWT 로 내 정보를 읽는다`() {
                // given: 사용자는 @BeforeEach 에서 넣는다

                // when
                val result = login(LOGIN_ID, PASSWORD)

                // then: 받은 JWT 가 실제로 문을 통과한다
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.tokenType").isEqualTo("Bearer")
                assertThat(result).bodyJson().extractingPath("$.expiresAt").isNotNull()
                val token = tokenOf(result)
                assertThat(me(token)).bodyJson().extractingPath("$.loginId").isEqualTo(LOGIN_ID)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `비밀번호가 틀리면 401 과 INVALID_CREDENTIALS 로 거절한다`() {
                // given: 사용자는 @BeforeEach 에서 넣는다

                // when
                val result = login(LOGIN_ID, "wrong-password")

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS")
            }

            @Test
            fun `없는 아이디면 비밀번호가 틀렸을 때와 같은 401 과 INVALID_CREDENTIALS 로 거절한다`() {
                // given: AUTH-05

                // when
                val result = login("nobody", PASSWORD)

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS")
            }

            @Test
            fun `아이디가 빠지면 400 과 INVALID_REQUEST 로 거절한다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.post().uri("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"password":"$PASSWORD"}""")
                    .exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(result).bodyJson().extractingPath("$.details[0]").asString().startsWith("loginId")
            }
        }
    }

    @Nested
    @DisplayName("GET /api/auth/me - 내 정보를 읽는다")
    inner class Me {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `유효한 JWT 면 내 번호, 로그인 아이디, 이름을 돌려준다`() {
                // given
                val user = checkNotNull(appUserMapper.findByLoginId(LOGIN_ID))
                val token = accessTokenIssuer.issue(user).accessToken

                // when
                val result = me(token)

                // then: 역할은 없다(APV-07)
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.userId").isEqualTo(user.userId.toInt())
                assertThat(result).bodyJson().extractingPath("$.loginId").isEqualTo(LOGIN_ID)
                assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("생산 관리자")
            }

            @Test
            fun `에이전트용 JWT 로도 누구를 대신하는지 읽는다`() {
                // given: 두 토큰을 다 받는다("묻지 않고 정한 것"의 AUTH-08)
                val user = checkNotNull(appUserMapper.findByLoginId(LOGIN_ID))
                val token = accessTokenIssuer.issueForAgent(user).accessToken

                // when
                val result = me(token)

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.loginId").isEqualTo(LOGIN_ID)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `JWT 가 없으면 401 과 UNAUTHENTICATED 로 거절한다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.get().uri("/api/auth/me").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            }

            @Test
            fun `실제 시각으로 12시간이 지난 JWT 면 401 과 UNAUTHENTICATED 로 거절한다`() {
                // given: AUTH-03. 하루 전에 받은 JWT
                val user = checkNotNull(appUserMapper.findByLoginId(LOGIN_ID))
                val yesterday = Clock.offset(Clock.systemUTC(), Duration.ofDays(-1))
                val expired = AccessTokenIssuer(jwtPublicKey, jwtPrivateKey, yesterday, TTL, AGENT_TTL).issue(user).accessToken

                // when
                val result = me(expired)

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            }

            @Test
            fun `다른 키로 서명한 JWT 면 401 과 UNAUTHENTICATED 로 거절한다`() {
                // given: 모양은 같지만 core 의 서명 키가 아닌 키로 서명했다
                val user = checkNotNull(appUserMapper.findByLoginId(LOGIN_ID))
                val other = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_BITS) }.generateKeyPair()
                val forged = AccessTokenIssuer(
                    other.public as RSAPublicKey,
                    other.private as RSAPrivateKey,
                    Clock.systemUTC(),
                    TTL,
                    AGENT_TTL,
                ).issue(user).accessToken

                // when
                val result = me(forged)

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            }

            @Test
            fun `JWT 를 받은 뒤 사용자가 없어졌으면 404 와 USER_NOT_FOUND 로 알린다`() {
                // given: 서명은 맞지만 DB 에 없는 번호
                val ghost = AppUser(appUserMapper.findNextAppUserId(), "ghost", "해시", "없는 사람")
                val token = accessTokenIssuer.issue(ghost).accessToken

                // when
                val result = me(token)

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("USER_NOT_FOUND")
            }
        }
    }

    @Nested
    @DisplayName("POST /api/auth/agent-token - 에이전트에게 넘길 JWT 를 받는다")
    inner class AgentToken {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `사람용 JWT 로 부르면 같은 사람을 대신하는 에이전트용 JWT 를 받고 그것으로 내 정보를 읽는다`() {
                // given: 로그인해 받은 사람용 JWT (AUTH-07)
                val human = tokenOf(login(LOGIN_ID, PASSWORD))

                // when
                val result = agentToken(human)

                // then: 1시간짜리다(AUTH-09). 받은 JWT 는 에이전트용이고 같은 사람이다
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.tokenType").isEqualTo("Bearer")
                assertThat(result).bodyJson().extractingPath("$.expiresAt").isNotNull()
                val agent = tokenOf(result)
                assertThat(agent).isNotEqualTo(human)
                assertThat(me(agent)).bodyJson().extractingPath("$.loginId").isEqualTo(LOGIN_ID)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `에이전트용 JWT 로 다시 받으려 하면 403 과 TOKEN_NOT_ALLOWED 로 거절한다`() {
                // given: 에이전트가 스스로 토큰을 늘려 가지 못한다("묻지 않고 정한 것"의 AUTH-07)
                val user = checkNotNull(appUserMapper.findByLoginId(LOGIN_ID))
                val agent = accessTokenIssuer.issueForAgent(user).accessToken

                // when
                val result = agentToken(agent)

                // then
                assertThat(result).hasStatus(HttpStatus.FORBIDDEN)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("TOKEN_NOT_ALLOWED")
            }

            @Test
            fun `JWT 가 없으면 401 과 UNAUTHENTICATED 로 거절한다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.post().uri("/api/auth/agent-token").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED")
            }

            @Test
            fun `사람용 JWT 를 받은 뒤 사용자가 없어졌으면 404 와 USER_NOT_FOUND 로 알린다`() {
                // given: 서명은 맞지만 DB 에 없는 번호
                val ghost = AppUser(appUserMapper.findNextAppUserId(), "ghost", "해시", "없는 사람")
                val token = accessTokenIssuer.issue(ghost).accessToken

                // when
                val result = agentToken(token)

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("USER_NOT_FOUND")
            }
        }
    }

    private fun agentToken(token: String) = mvc.post().uri("/api/auth/agent-token")
        .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        .exchange()

    private fun login(
        loginId: String,
        password: String,
    ) = mvc.post().uri("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""{"loginId":"$loginId","password":"$password"}""")
        .exchange()

    private fun me(token: String) = mvc.get().uri("/api/auth/me")
        .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        .exchange()

    private fun tokenOf(result: MvcTestResult): String =
        Regex("\"accessToken\":\"([^\"]+)\"").find(result.response.contentAsString)?.groupValues?.get(1)
            ?: error("응답에 accessToken 이 없다")

    companion object {
        private const val LOGIN_ID = "planner"
        private const val PASSWORD = "secret-password"
        private const val KEY_BITS = 2048
        private val TTL: Duration = Duration.ofHours(12)
        private val AGENT_TTL: Duration = Duration.ofHours(1)
    }
}
