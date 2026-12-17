package com.minierp.core.auth.support

import com.minierp.core.auth.domain.AppUser
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** JWT 를 만드는 것을 스프링 없이 확인한다. 받는 쪽처럼 검증 키로 풀어 본다. */
class AccessTokenIssuerUnitTest {

    private val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_BITS) }.generateKeyPair()
    private val publicKey = keyPair.public as RSAPublicKey
    private val issuer = AccessTokenIssuer(
        publicKey,
        keyPair.private as RSAPrivateKey,
        Clock.fixed(NOW, ZoneOffset.UTC),
        Duration.ofHours(12),
    )

    @Nested
    @DisplayName("issue - 사용자의 JWT 를 만든다")
    inner class Issue {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `RS256 으로 서명하고 사용자 번호와 로그인 아이디를 담는다`() {
                // given
                val user = AppUser(7, "planner", "해시", "생산 관리자")

                // when
                val token = issuer.issue(user)

                // then: 검증 키로 서명을 확인한다. 발급 시각이 고정이라 만료는 보지 않는다
                val decoder = NimbusJwtDecoder.withPublicKey(publicKey).build()
                decoder.setJwtValidator { OAuth2TokenValidatorResult.success() }
                val jwt = decoder.decode(token.accessToken)
                assertThat(jwt.headers["alg"]).isEqualTo("RS256")
                assertThat(jwt.subject).isEqualTo("7")
                assertThat(jwt.getClaimAsString("login_id")).isEqualTo("planner")
                assertThat(jwt.getClaimAsString("iss")).isEqualTo(AccessTokenIssuer.ISSUER)
            }

            @Test
            fun `실제 시각으로 12시간 뒤에 만료된다`() {
                // given: AUTH-03. 게임 시계가 아니라 주입받은 실제 시계로 잰다
                val user = AppUser(7, "planner", "해시", "생산 관리자")

                // when
                val token = issuer.issue(user)

                // then
                assertThat(token.expiresAt).isEqualTo(NOW.plus(Duration.ofHours(12)))
            }
        }
    }

    companion object {
        private const val KEY_BITS = 2048
        private val NOW: Instant = Instant.parse("2026-12-17T00:00:00Z")
    }
}
