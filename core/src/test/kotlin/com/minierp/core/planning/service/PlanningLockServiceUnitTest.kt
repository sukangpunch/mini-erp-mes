package com.minierp.core.planning.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.planning.domain.PlanningLock
import com.minierp.core.planning.exception.PlanningErrorCode.ALREADY_RUNNING
import com.minierp.core.planning.mapper.PlanningLockMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.dao.CannotAcquireLockException

/** 계획의 잠금을 매퍼 없이 확인한다. 정말로 잠기는지는 PlanningLockMapperTest 와 PlanningFacadeConcurrencyTest 가 본다. */
class PlanningLockServiceUnitTest {

    private val planningLockMapper = mockk<PlanningLockMapper>()
    private val planningLockService = PlanningLockService(planningLockMapper)

    @Nested
    @DisplayName("acquire - 계획의 열쇠를 잡는다")
    inner class Acquire {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `아무도 잡고 있지 않으면 잡는다`() {
                // given
                every { planningLockMapper.findForUpdateNowait() } returns PlanningLock("PLANNING")

                // when & then
                assertThatCode { planningLockService.acquire() }.doesNotThrowAnyException()
                verify(exactly = 1) { planningLockMapper.findForUpdateNowait() }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `다른 계획이 잡고 있으면 이미 실행 중이라고 알린다`() {
                // given: Oracle 이 기다리지 않고 오류를 냈다
                every { planningLockMapper.findForUpdateNowait() } throws CannotAcquireLockException("ORA-00054")

                // when & then
                assertThatThrownBy { planningLockService.acquire() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(ALREADY_RUNNING)
            }

            @Test
            fun `열쇠의 줄이 없으면 잠긴 것으로 치지 않고 멈춘다`() {
                // given: 스키마 파일이 넣어 둔 줄이 지워졌다. 잠글 것이 없으면 아무도 막지 못한다
                every { planningLockMapper.findForUpdateNowait() } returns null

                // when & then
                assertThatThrownBy { planningLockService.acquire() }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }
}
