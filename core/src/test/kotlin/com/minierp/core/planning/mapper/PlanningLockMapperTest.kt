package com.minierp.core.planning.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.planning.domain.PlanningLock
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.transaction.support.TransactionTemplate
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 계획의 열쇠를 잠그는 SQL 을 실제 Oracle 에서 확인한다.
 * 잠금은 트랜잭션 둘이 있어야 볼 수 있으므로 롤백으로 감싸지 않는다. 쓰는 것이 없어 지울 것도 없다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class PlanningLockMapperTest {

    @Autowired
    lateinit var planningLockMapper: PlanningLockMapper

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

    @Nested
    @DisplayName("findForUpdateNowait - 계획의 열쇠를 잠근다")
    inner class FindForUpdateNowait {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `스키마 파일이 넣어 둔 하나뿐인 줄을 잠그고 돌려준다`() {
                // given: 아무도 잠그지 않았다

                // when
                val lock = transactionTemplate.execute { planningLockMapper.findForUpdateNowait() }

                // then
                assertThat(lock).isEqualTo(PlanningLock("PLANNING"))
            }

            @Test
            fun `잠근 트랜잭션이 끝나면 다른 트랜잭션이 잠글 수 있다`() {
                // given: 한 번 잠갔다가 트랜잭션이 끝났다
                transactionTemplate.execute { planningLockMapper.findForUpdateNowait() }

                // when
                val lock = lockInAnotherTransaction()

                // then
                assertThat(lock).isNotNull()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `다른 트랜잭션이 잠가 두었으면 기다리지 않고 바로 실패한다`() {
                // given & when: 이 트랜잭션이 잠근 채로 있는 동안 다른 트랜잭션이 잠그려 한다
                transactionTemplate.execute {
                    planningLockMapper.findForUpdateNowait()

                    // then: 풀릴 때까지 기다리지 않는다. 기다렸다면 여기서 시간 초과로 끝난다
                    assertThatThrownBy { lockInAnotherTransaction() }
                        .isInstanceOf(ExecutionException::class.java)
                        .hasCauseInstanceOf(PessimisticLockingFailureException::class.java)
                }
            }
        }
    }

    // 트랜잭션은 스레드에 묶여 있다. 다른 스레드에서 열어야 다른 연결의 다른 트랜잭션이 된다
    private fun lockInAnotherTransaction(): PlanningLock? {
        val other = Executors.newSingleThreadExecutor()
        try {
            return other.submit<PlanningLock?> { transactionTemplate.execute { planningLockMapper.findForUpdateNowait() } }.get(10, TimeUnit.SECONDS)
        } finally {
            other.shutdownNow()
        }
    }
}
