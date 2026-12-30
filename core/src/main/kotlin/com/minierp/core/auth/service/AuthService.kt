package com.minierp.core.auth.service

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.dto.internal.AccessTokenDto
import com.minierp.core.auth.exception.AuthErrorCode.INVALID_CREDENTIALS
import com.minierp.core.auth.exception.AuthErrorCode.USER_NOT_FOUND
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.global.exception.BusinessException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthService(
    private val appUserMapper: AppUserMapper,

    private val accessTokenIssuer: AccessTokenIssuer,
    private val passwordEncoder: PasswordEncoder,
) {

    // 없는 아이디에도 같은 비용으로 맞춰 볼 값. 비교를 건너뛰면 응답 시간으로 아이디가 있는지 드러난다(AUTH-05)
    private val dummyPasswordHash = checkNotNull(passwordEncoder.encode(DUMMY_PASSWORD))

    @Transactional(readOnly = true)
    fun login(
        loginId: String,
        password: String,
    ): AccessTokenDto {
        val user = appUserMapper.findByLoginId(loginId)

        // 아이디가 없을 때와 비밀번호가 틀렸을 때 같은 오류다(AUTH-05)
        val matched = passwordEncoder.matches(password, user?.passwordHash ?: dummyPasswordHash)
        if (user == null || !matched) {
            throw BusinessException(INVALID_CREDENTIALS)
        }
        return accessTokenIssuer.issue(user)
    }

    @Transactional(readOnly = true)
    fun findMe(userId: Long): AppUser =
        appUserMapper.findByUserId(userId) ?: throw BusinessException(USER_NOT_FOUND)

    /** 사람을 대신해 에이전트가 들 토큰. 같은 사용자 번호를 담아 호출 기록이 그 사람을 가리킨다(AUTH-07) */
    @Transactional(readOnly = true)
    fun issueAgentToken(userId: Long): AccessTokenDto =
        accessTokenIssuer.issueForAgent(findMe(userId))

    /** 같은 아이디가 이미 있으면 비밀번호를 바꾸지 않는다(AUTH-06). 만들었으면 true 다. */
    @Transactional
    fun createUserIfMissing(
        loginId: String,
        password: String,
        displayName: String,
    ): Boolean {
        if (appUserMapper.findByLoginId(loginId) != null) {
            return false
        }

        val passwordHash = checkNotNull(passwordEncoder.encode(password))
        appUserMapper.insertAppUser(AppUser(appUserMapper.findNextAppUserId(), loginId, passwordHash, displayName))
        return true
    }

    companion object {
        private const val DUMMY_PASSWORD = "no-such-user"
    }
}
