package com.minierp.core.master.service

import com.minierp.core.master.domain.Line
import com.minierp.core.master.domain.LineType
import com.minierp.core.master.mapper.LineMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 라인 서비스의 로직을 매퍼 없이 확인한다. SQL 은 LineMapperTest 가 본다. */
class LineServiceUnitTest {

    private val lineMapper = mockk<LineMapper>()
    private val lineService = LineService(lineMapper)

    @Nested
    @DisplayName("findAll - 라인을 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 라인을 그대로 돌려준다`() {
                // given
                val lines = listOf(Line(1, "사출 1라인", LineType.INJECTION), Line(4, "조립 1라인", LineType.ASSEMBLY))
                every { lineMapper.findAll() } returns lines

                // when & then
                assertThat(lineService.findAll()).isEqualTo(lines)
            }
        }
    }
}
