package com.minierp.core.auth.service

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.dto.internal.AccessTokenDto
import com.minierp.core.auth.exception.AuthErrorCode.INVALID_CREDENTIALS
import com.minierp.core.auth.exception.AuthErrorCode.USER_NOT_FOUND
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.auth.support.AccessTokenIssuer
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

    @Transactional(readOnly = true)
    fun login(
        loginId: String,
        password: String,
    ): AccessTokenDto {
        val user = appUserMapper.findByLoginId(loginId)

        // 아이디가 없을 때와 비밀번호가 틀렸을 때 같은 오류다(AUTH-05)
        if (user == null || !passwordEncoder.matches(password, user.passwordHash)) {
            throw BusinessException(INVALID_CREDENTIALS)
        }
        return accessTokenIssuer.issue(user)
    }

    @Transactional(readOnly = true)
    fun findMe(userId: Long): AppUser =
        appUserMapper.findByUserId(userId) ?: throw BusinessException(USER_NOT_FOUND)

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
}
