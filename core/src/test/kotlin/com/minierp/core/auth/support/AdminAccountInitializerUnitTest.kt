package com.minierp.core.auth.support

import com.minierp.core.auth.service.AuthService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.boot.DefaultApplicationArguments

/** core 가 켜질 때 첫 계정을 만드는 것을 스프링 없이 확인한다(AUTH-06). */
class AdminAccountInitializerUnitTest {

    private val authService = mockk<AuthService>()

    @Nested
    @DisplayName("run - 켜질 때 첫 계정을 만든다")
    inner class Run {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `아이디와 비밀번호가 있으면 없을 때만 만들도록 서비스에 넘긴다`() {
                // given
                every { authService.createUserIfMissing("admin", "secret", "관리자") } returns true

                // when
                AdminAccountInitializer(authService, "admin", "secret").run(DefaultApplicationArguments())

                // then
                verify(exactly = 1) { authService.createUserIfMissing("admin", "secret", "관리자") }
            }

            @Test
            fun `비밀번호가 비어 있으면 만들지 않는다`() {
                // given: 테스트와 키만 넣은 로컬 실행. 저장소에 비밀번호를 남기지 않는다

                // when
                AdminAccountInitializer(authService, "admin", "").run(DefaultApplicationArguments())

                // then
                verify(exactly = 0) { authService.createUserIfMissing(any(), any(), any()) }
            }

            @Test
            fun `아이디가 비어 있으면 만들지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when
                AdminAccountInitializer(authService, " ", "secret").run(DefaultApplicationArguments())

                // then
                verify(exactly = 0) { authService.createUserIfMissing(any(), any(), any()) }
            }
        }
    }
}
