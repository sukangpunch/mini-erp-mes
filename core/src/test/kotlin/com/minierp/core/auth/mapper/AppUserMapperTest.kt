package com.minierp.core.auth.mapper

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional

/** 사용자 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class AppUserMapperTest {

    @Autowired
    lateinit var appUserMapper: AppUserMapper

    @Nested
    @DisplayName("findNextAppUserId - 사용자 번호를 시퀀스에서 받는다")
    inner class FindNextAppUserId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = appUserMapper.findNextAppUserId()
                val second = appUserMapper.findNextAppUserId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertAppUser - 사용자를 넣는다")
    inner class InsertAppUser {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 줄을 번호와 로그인 아이디로 읽으면 같은 내용이다`() {
                // given
                val user = user("planner")

                // when
                appUserMapper.insertAppUser(user)

                // then
                assertThat(appUserMapper.findByUserId(user.userId)).isEqualTo(user)
                assertThat(appUserMapper.findByLoginId("planner")).isEqualTo(user)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 로그인 아이디를 두 번 넣지 못한다`() {
                // given
                appUserMapper.insertAppUser(user("planner"))

                // when & then: uk_app_user_login_id
                assertThatThrownBy { appUserMapper.insertAppUser(user("planner")) }
                    .isInstanceOf(DuplicateKeyException::class.java)
                    .hasMessageContaining("UK_APP_USER_LOGIN_ID")
            }
        }
    }

    @Nested
    @DisplayName("findByLoginId - 로그인 아이디로 사용자를 읽는다")
    inner class FindByLoginId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 아이디면 null 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(appUserMapper.findByLoginId("nobody")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findByUserId - 번호로 사용자를 읽는다")
    inner class FindByUserId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 번호면 null 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(appUserMapper.findByUserId(-1)).isNull()
            }
        }
    }

    private fun user(loginId: String) = AppUser(
        userId = appUserMapper.findNextAppUserId(),
        loginId = loginId,
        passwordHash = "{bcrypt}해시",
        displayName = "생산 관리자",
    )
}
