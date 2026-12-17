package com.minierp.core.auth.support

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
 */
class AccessTokenIssuer(
    publicKey: RSAPublicKey,
    privateKey: RSAPrivateKey,
    private val realClock: Clock,
    private val ttl: Duration,
) {

    private val encoder = NimbusJwtEncoder(ImmutableJWKSet(JWKSet(RSAKey.Builder(publicKey).privateKey(privateKey).build())))

    fun issue(user: AppUser): AccessTokenDto {
        val issuedAt = Instant.now(realClock)
        val expiresAt = issuedAt.plus(ttl)
        val claims = JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(user.userId.toString())
            .claim(LOGIN_ID_CLAIM, user.loginId)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .build()

        val header = JwsHeader.with(SignatureAlgorithm.RS256).build()
        return AccessTokenDto(encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue, expiresAt)
    }

    companion object {
        /** 받는 쪽이 이 값인지도 본다 */
        const val ISSUER = "mini-erp-mes-core"
        private const val LOGIN_ID_CLAIM = "login_id"
    }
}
