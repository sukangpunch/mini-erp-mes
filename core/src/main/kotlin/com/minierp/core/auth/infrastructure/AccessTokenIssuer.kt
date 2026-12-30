package com.minierp.core.auth.infrastructure

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.dto.internal.AccessTokenDto
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * 사용자의 JWT 를 RS256 으로 서명해 만든다(AUTH-02).
 * 시계는 게임 시계가 아니라 실제 시계다. 받는 쪽의 라이브러리가 시스템 시계로 만료를 보기 때문이다(AUTH-03).
 * 사람용과 에이전트용을 scope 로 나눈다. 에이전트가 사람의 토큰을 들면 승인까지 할 수 있기 때문이다(APV-07, AUTH-07).
 */
class AccessTokenIssuer(
    publicKey: RSAPublicKey,
    privateKey: RSAPrivateKey,
    private val realClock: Clock,
    private val ttl: Duration,
    private val agentTtl: Duration,
) {

    private val encoder = NimbusJwtEncoder(ImmutableJWKSet(JWKSet(RSAKey.Builder(publicKey).privateKey(privateKey).build())))

    /** 로그인한 사람의 토큰. 승인과 거절을 부른다 */
    fun issue(user: AppUser): AccessTokenDto = issue(user, HUMAN_SCOPE, ttl)

    /** 사람을 대신해 에이전트가 들고 /mcp 를 부르는 토큰. 새어도 오래 쓰지 못하게 짧다(AUTH-09) */
    fun issueForAgent(user: AppUser): AccessTokenDto = issue(user, AGENT_SCOPE, agentTtl)

    private fun issue(
        user: AppUser,
        scope: String,
        lifetime: Duration,
    ): AccessTokenDto {
        val issuedAt = Instant.now(realClock)
        val expiresAt = issuedAt.plus(lifetime)
        val claims = JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(user.userId.toString())
            .claim(LOGIN_ID_CLAIM, user.loginId)
            .claim(SCOPE_CLAIM, scope)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .build()

        val header = JwsHeader.with(SignatureAlgorithm.RS256).build()
        return AccessTokenDto(encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue, expiresAt)
    }

    companion object {
        /** 받는 쪽이 이 값인지도 본다 */
        const val ISSUER = "mini-erp-mes-core"
        const val HUMAN_SCOPE = "human"
        const val AGENT_SCOPE = "agent"
        private const val LOGIN_ID_CLAIM = "login_id"

        // 스프링 시큐리티가 이 칸을 읽어 SCOPE_{값} 권한으로 바꾼다
        private const val SCOPE_CLAIM = "scope"
    }
}
