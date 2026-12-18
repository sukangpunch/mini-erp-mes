package com.minierp.core.auth.support

import com.minierp.core.auth.service.AuthService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

/**
 * core 가 켜질 때 환경 변수의 첫 계정을 없으면 만든다(APV-08, AUTH-06).
 * 저장소에 비밀번호를 남기지 않으려고 로컬은 커밋하지 않는 application-local.yml, 서버는 Vault 에서 받는다.
 */
@Component
class AdminAccountInitializer(
    private val authService: AuthService,

    @Value("\${minierp.auth.admin.login-id}") private val loginId: String,
    @Value("\${minierp.auth.admin.password}") private val password: String,
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        if (loginId.isBlank() || password.isBlank()) {
            log.info("ADMIN_LOGIN_ID 나 ADMIN_PASSWORD 가 비어 첫 계정을 만들지 않는다")
            return
        }

        if (authService.createUserIfMissing(loginId, password, DISPLAY_NAME)) {
            log.info("첫 계정을 만들었다: {}", loginId)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AdminAccountInitializer::class.java)
        private const val DISPLAY_NAME = "관리자"
    }
}
