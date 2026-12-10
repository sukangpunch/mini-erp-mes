package com.minierp.core.flow.service

import com.minierp.core.flow.mapper.ResetMapper
import io.mockk.just
import io.mockk.every
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 초기화의 비우기가 매퍼에 그대로 넘어가는지 확인한다. 무엇이 비는지는 ResetMapperTest 가 본다. */
class ResetServiceUnitTest {

    private val resetMapper = mockk<ResetMapper>()
    private val resetService = ResetService(resetMapper)

    @Nested
    @DisplayName("deleteTransactionTables - 거래와 시계의 테이블을 비운다")
    inner class DeleteTransactionTables {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `비우면 매퍼의 비우기를 한 번 부른다`() {
                // given
                every { resetMapper.deleteTransactionTables() } just runs

                // when
                resetService.deleteTransactionTables()

                // then
                verify(exactly = 1) { resetMapper.deleteTransactionTables() }
            }
        }
    }
}
