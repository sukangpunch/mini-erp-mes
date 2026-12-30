package com.minierp.core.auth.config

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.auth.infrastructure.JsonAccessDeniedHandler
import com.minierp.core.auth.infrastructure.JsonAuthenticationEntryPoint
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.OrRequestMatcher
import tools.jackson.databind.json.JsonMapper
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.time.Clock
import java.time.Duration
import java.util.Base64

/**
 * 어느 주소에 로그인이 필요한지와 JWT 를 만들고 검사하는 장치. 요청이 컨트롤러와 MCP 도구에 닿기 전에 검사한다(AUTH-04).
 * 세션과 쿠키를 쓰지 않고 요청마다 Authorization 머리글의 JWT 만 본다.
 */
@Configuration
class SecurityConfig {

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        jsonMapper: JsonMapper,
    ): SecurityFilterChain {
        val entryPoint = JsonAuthenticationEntryPoint(jsonMapper)
        val accessDeniedHandler = JsonAccessDeniedHandler(jsonMapper)
        val protectedPaths = matcherOf(AGENT_PATHS + HUMAN_PATHS + EITHER_PATHS)
        val headerResolver = DefaultBearerTokenResolver()
        http
            // 쿠키로 로그인하지 않으므로 다른 사이트가 쿠키를 실어 보내는 공격(CSRF)이 성립하지 않는다. 켜 두면 웹의 POST 가 모두 403 이다
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                // 이번에는 MCP 와 변경안, 문서 넣기, 내 정보만 막는다. 다른 API 는 웹에 로그인 칸이 생길 때까지 연다(AUTH-01)
                // 에이전트는 도구만, 사람은 승인과 에이전트용 토큰 받기만 한다(AUTH-08)
                it.requestMatchers(matcherOf(AGENT_PATHS)).hasAuthority(AGENT_AUTHORITY)
                it.requestMatchers(matcherOf(HUMAN_PATHS)).hasAuthority(HUMAN_AUTHORITY)
                // authenticated() 는 scope 를 보지 않아 옛 JWT 도 통과시킨다. 두 종류 가운데 하나여야 한다
                it.requestMatchers(matcherOf(EITHER_PATHS)).hasAnyAuthority(HUMAN_AUTHORITY, AGENT_AUTHORITY)
                it.anyRequest().permitAll()
            }
            .oauth2ResourceServer {
                it.jwt { }
                // 여는 주소에서는 JWT 를 읽지 않는다. 읽으면 만료된 JWT 를 실은 채 다시 로그인하려는 요청까지 401 이 된다
                it.bearerTokenResolver { request -> if (protectedPaths.matches(request)) headerResolver.resolve(request) else null }
                it.authenticationEntryPoint(entryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
            }
            .exceptionHandling {
                it.authenticationEntryPoint(entryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
            }
        return http.build()
    }

    private fun matcherOf(paths: Array<String>) = OrRequestMatcher(paths.map { PathPatternRequestMatcher.withDefaults().matcher(it) })

    @Bean
    fun jwtPublicKey(@Value("\${minierp.auth.jwt.public-key}") base64: String): RSAPublicKey =
        KeyFactory.getInstance(RSA).generatePublic(X509EncodedKeySpec(decode(base64))) as RSAPublicKey

    @Bean
    fun jwtPrivateKey(@Value("\${minierp.auth.jwt.private-key}") base64: String): RSAPrivateKey =
        KeyFactory.getInstance(RSA).generatePrivate(PKCS8EncodedKeySpec(decode(base64))) as RSAPrivateKey

    /** 서명, 만료, 발급자를 본다. 만료는 실제 시각이다(AUTH-03) */
    @Bean
    fun jwtDecoder(jwtPublicKey: RSAPublicKey): JwtDecoder =
        NimbusJwtDecoder.withPublicKey(jwtPublicKey).build().apply {
            setJwtValidator(JwtValidators.createDefaultWithIssuer(AccessTokenIssuer.ISSUER))
        }

    /** 게임 시계(clock 빈)를 쓰지 않으려고 실제 시계를 여기서 만들어 넘긴다. 빈으로 두면 Clock 을 받는 곳이 헷갈린다 */
    @Bean
    fun accessTokenIssuer(
        jwtPublicKey: RSAPublicKey,
        jwtPrivateKey: RSAPrivateKey,
        @Value("\${minierp.auth.jwt.ttl}") ttl: Duration,
        @Value("\${minierp.auth.jwt.agent-ttl}") agentTtl: Duration,
    ): AccessTokenIssuer = AccessTokenIssuer(jwtPublicKey, jwtPrivateKey, Clock.systemUTC(), ttl, agentTtl)

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    private fun decode(base64: String): ByteArray = Base64.getDecoder().decode(base64.trim())

    companion object {
        private const val RSA = "RSA"
        private const val AGENT_AUTHORITY = "SCOPE_${AccessTokenIssuer.AGENT_SCOPE}"
        private const val HUMAN_AUTHORITY = "SCOPE_${AccessTokenIssuer.HUMAN_SCOPE}"
        private val AGENT_PATHS = arrayOf(
            "/mcp",
            "/mcp/**",
        )
        private val HUMAN_PATHS = arrayOf(
            "/api/change-requests",
            "/api/change-requests/**",
            "/api/auth/agent-token",
            // 문서 검색의 원문을 넣고 바꾸고 지운다(DOC-02)
            "/api/document/**",
        )
        private val EITHER_PATHS = arrayOf(
            "/api/auth/me",
        )
    }
}
