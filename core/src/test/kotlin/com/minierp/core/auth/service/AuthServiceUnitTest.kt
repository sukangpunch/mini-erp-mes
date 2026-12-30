package com.minierp.core.auth.service

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.dto.internal.AccessTokenDto
import com.minierp.core.auth.exception.AuthErrorCode.INVALID_CREDENTIALS
import com.minierp.core.auth.exception.AuthErrorCode.USER_NOT_FOUND
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.global.exception.BusinessException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.spyk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.time.Instant

/** 로그인 서비스의 로직을 매퍼 없이 확인한다. 비밀번호는 실제 BCrypt 로 맞춰 본다. SQL 은 AppUserMapperTest 가 본다. */
class AuthServiceUnitTest {

    private val appUserMapper = mockk<AppUserMapper>()
    private val accessTokenIssuer = mockk<AccessTokenIssuer>()
    private val passwordEncoder = BCryptPasswordEncoder(BCRYPT_STRENGTH)
    private val authService = AuthService(appUserMapper, accessTokenIssuer, passwordEncoder)

    @Nested
    @DisplayName("login - 로그인 아이디와 비밀번호로 JWT 를 받는다")
    inner class Login {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `비밀번호가 맞으면 그 사용자의 JWT 를 돌려준다`() {
                // given
                val user = user()
                val token = AccessTokenDto("jwt", Instant.parse("2026-12-17T12:00:00Z"))
                every { appUserMapper.findByLoginId("planner") } returns user
                every { accessTokenIssuer.issue(user) } returns token

                // when & then
                assertThat(authService.login("planner", PASSWORD)).isEqualTo(token)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `비밀번호가 틀리면 INVALID_CREDENTIALS 로 거절하고 JWT 를 만들지 않는다`() {
                // given
                every { appUserMapper.findByLoginId("planner") } returns user()

                // when & then
                assertThatThrownBy { authService.login("planner", "wrong-password") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_CREDENTIALS)
                    }
                verify(exactly = 0) { accessTokenIssuer.issue(any()) }
            }

            @Test
            fun `없는 아이디면 비밀번호가 틀렸을 때와 같은 INVALID_CREDENTIALS 로 거절한다`() {
                // given: 어느 아이디가 있는지 밖에서 알 수 없어야 한다(AUTH-05)
                every { appUserMapper.findByLoginId("nobody") } returns null

                // when & then
                assertThatThrownBy { authService.login("nobody", PASSWORD) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_CREDENTIALS)
                    }
            }

            @Test
            fun `없는 아이디여도 비밀번호를 한 번 맞춰 보아 응답 시간으로 아이디가 있는지 드러나지 않는다`() {
                // given: BCrypt 비교를 건너뛰면 없는 아이디만 빨리 답한다(AUTH-05)
                val encoder = spyk(BCryptPasswordEncoder(BCRYPT_STRENGTH))
                val service = AuthService(appUserMapper, accessTokenIssuer, encoder)
                every { appUserMapper.findByLoginId("nobody") } returns null

                // when
                runCatching { service.login("nobody", PASSWORD) }

                // then
                verify(exactly = 1) { encoder.matches(PASSWORD, any()) }
            }
        }
    }

    @Nested
    @DisplayName("findMe - 번호로 사용자를 읽는다")
    inner class FindMe {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 번호면 그 사용자를 돌려준다`() {
                // given
                val user = user()
                every { appUserMapper.findByUserId(7) } returns user

                // when & then
                assertThat(authService.findMe(7)).isEqualTo(user)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `JWT 를 받은 뒤 사용자가 지워졌으면 USER_NOT_FOUND 로 알린다`() {
                // given
                every { appUserMapper.findByUserId(7) } returns null

                // when & then
                assertThatThrownBy { authService.findMe(7) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(USER_NOT_FOUND)
                    }
            }
        }
    }

    @Nested
    @DisplayName("issueAgentToken - 사람을 대신할 에이전트용 JWT 를 받는다")
    inner class IssueAgentToken {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 번호면 그 사용자의 에이전트용 JWT 를 돌려준다`() {
                // given: AUTH-07. 같은 사용자를 대신하므로 호출 기록이 그 사람을 가리킨다
                val user = user()
                val token = AccessTokenDto("agent-jwt", Instant.parse("2026-12-17T01:00:00Z"))
                every { appUserMapper.findByUserId(7) } returns user
                every { accessTokenIssuer.issueForAgent(user) } returns token

                // when & then
                assertThat(authService.issueAgentToken(7)).isEqualTo(token)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `사람용 JWT 를 받은 뒤 사용자가 지워졌으면 USER_NOT_FOUND 로 알리고 JWT 를 만들지 않는다`() {
                // given
                every { appUserMapper.findByUserId(7) } returns null

                // when & then
                assertThatThrownBy { authService.issueAgentToken(7) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(USER_NOT_FOUND)
                    }
                verify(exactly = 0) { accessTokenIssuer.issueForAgent(any()) }
            }
        }
    }

    @Nested
    @DisplayName("createUserIfMissing - 같은 아이디가 없을 때만 사용자를 만든다")
    inner class CreateUserIfMissing {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 아이디면 비밀번호를 BCrypt 로 바꿔 넣는다`() {
                // given
                val inserted = slot<AppUser>()
                every { appUserMapper.findByLoginId("admin") } returns null
                every { appUserMapper.findNextAppUserId() } returns 11
                every { appUserMapper.insertAppUser(capture(inserted)) } just runs

                // when
                val created = authService.createUserIfMissing("admin", PASSWORD, "관리자")

                // then: 비밀번호를 그대로 적지 않는다
                assertThat(created).isTrue()
                assertThat(inserted.captured.userId).isEqualTo(11)
                assertThat(inserted.captured.loginId).isEqualTo("admin")
                assertThat(inserted.captured.displayName).isEqualTo("관리자")
                assertThat(inserted.captured.passwordHash).isNotEqualTo(PASSWORD)
                assertThat(passwordEncoder.matches(PASSWORD, inserted.captured.passwordHash)).isTrue()
            }

            @Test
            fun `이미 있는 아이디면 비밀번호를 바꾸지 않고 그대로 둔다`() {
                // given: AUTH-06
                every { appUserMapper.findByLoginId("admin") } returns user(loginId = "admin")

                // when
                val created = authService.createUserIfMissing("admin", "new-password", "관리자")

                // then
                assertThat(created).isFalse()
                verify(exactly = 0) { appUserMapper.insertAppUser(any()) }
            }
        }
    }

    private fun user(loginId: String = "planner") = AppUser(
        userId = 7,
        loginId = loginId,
        passwordHash = passwordEncoder.encode(PASSWORD).orEmpty(),
        displayName = "생산 관리자",
    )

    companion object {
        private const val PASSWORD = "secret-password"

        // 단위 테스트를 빨리 돌리려고 BCrypt 의 반복을 줄인다. 실제 설정의 값은 SecurityConfig 에 있다
        private const val BCRYPT_STRENGTH = 4
    }
}
