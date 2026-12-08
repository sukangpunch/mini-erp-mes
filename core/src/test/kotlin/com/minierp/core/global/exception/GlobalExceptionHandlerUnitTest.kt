package com.minierp.core.global.exception

import com.minierp.core.global.response.ErrorResponse
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.DUPLICATE_CUSTOMER_PO_NO
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.SALES_ORDER_NOT_FOUND
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.MessageSourceResolvable
import org.springframework.http.HttpInputMessage
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.FieldError
import org.springframework.validation.method.ParameterValidationResult
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

/**
 * 예외가 정해진 모양의 오류 응답으로 바뀌는지 확인한다. 스프링을 띄우지 않고 처리기를 직접 부른다.
 * 실제 요청에서 이 처리기가 불리는지는 컨트롤러의 통합 테스트가 본다.
 */
class GlobalExceptionHandlerUnitTest {

    private val handler = GlobalExceptionHandler()

    @Nested
    @DisplayName("handleBusiness - 업무 규칙을 어긴 예외를 응답으로 바꾼다")
    inner class HandleBusiness {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `업무 예외를 받으면 오류 코드의 상태와 코드와 메시지에 details 를 담아 돌려준다`() {
                // given
                val exception = BusinessException(DUPLICATE_CUSTOMER_PO_NO, listOf("이미 있는 수주: SO-1"))

                // when
                val response = handler.handleBusiness(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.CONFLICT)
                assertThat(response.body).isEqualTo(
                    ErrorResponse(
                        code = "SALES_ORDER_DUPLICATE_CUSTOMER_PO_NO",
                        message = "같은 고객 발주번호의 수주가 이미 있고 내용이 다릅니다",
                        details = listOf("이미 있는 수주: SO-1"),
                    ),
                )
            }

            @Test
            fun `details 없이 던진 업무 예외는 빈 details 로 돌려준다`() {
                // given
                val exception = BusinessException(SALES_ORDER_NOT_FOUND)

                // when
                val response = handler.handleBusiness(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.NOT_FOUND)
                assertThat(response.body?.details).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("handleInvalidBody - 요청 본문의 검증에서 걸린 것을 응답으로 바꾼다")
    inner class HandleInvalidBody {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `틀린 칸이 여럿이면 칸의 이름과 이유를 이름 순으로 모두 담는다`() {
                // given
                val exception = mockk<MethodArgumentNotValidException>()
                every { exception.bindingResult.fieldErrors } returns listOf(
                    FieldError("request", "lines", "줄이 하나 이상 있어야 합니다"),
                    FieldError("request", "customerId", "고객은 꼭 있어야 합니다"),
                )

                // when
                val response = handler.handleInvalidBody(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
                assertThat(response.body?.code).isEqualTo("INVALID_REQUEST")
                assertThat(response.body?.details).containsExactly(
                    "customerId: 고객은 꼭 있어야 합니다",
                    "lines: 줄이 하나 이상 있어야 합니다",
                )
            }
        }
    }

    @Nested
    @DisplayName("handleInvalidParameter - 주소와 쿼리 파라미터의 검증에서 걸린 것을 응답으로 바꾼다")
    inner class HandleInvalidParameter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `틀린 파라미터의 이름과 이유를 담는다`() {
                // given
                val error = mockk<MessageSourceResolvable>()
                every { error.defaultMessage } returns "100 이하여야 합니다"
                val result = mockk<ParameterValidationResult>()
                every { result.resolvableErrors } returns listOf(error)
                every { result.methodParameter.parameterName } returns "size"
                val exception = mockk<HandlerMethodValidationException>()
                every { exception.parameterValidationResults } returns listOf(result)

                // when
                val response = handler.handleInvalidParameter(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
                assertThat(response.body?.code).isEqualTo("INVALID_REQUEST")
                assertThat(response.body?.details).containsExactly("size: 100 이하여야 합니다")
            }
        }
    }

    @Nested
    @DisplayName("handleTypeMismatch - 값을 타입으로 바꾸지 못한 것을 응답으로 바꾼다")
    inner class HandleTypeMismatch {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `숫자여야 하는 파라미터에 글자가 오면 그 파라미터의 이름을 담는다`() {
                // given
                val exception = mockk<MethodArgumentTypeMismatchException>()
                every { exception.name } returns "page"

                // when
                val response = handler.handleTypeMismatch(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
                assertThat(response.body?.code).isEqualTo("INVALID_REQUEST")
                assertThat(response.body?.details).containsExactly("page: 값의 모양이 올바르지 않습니다")
            }
        }
    }

    @Nested
    @DisplayName("handleMissingParameter - 꼭 있어야 하는 파라미터가 없는 것을 응답으로 바꾼다")
    inner class HandleMissingParameter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 파라미터의 이름을 담는다`() {
                // given
                val exception = MissingServletRequestParameterException("from", "LocalDate")

                // when
                val response = handler.handleMissingParameter(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
                assertThat(response.body?.code).isEqualTo("INVALID_REQUEST")
                assertThat(response.body?.details).containsExactly("from: 꼭 있어야 합니다")
            }
        }
    }

    @Nested
    @DisplayName("handleUnreadable - 읽을 수 없는 요청을 응답으로 바꾼다")
    inner class HandleUnreadable {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `요청을 읽지 못하면 안쪽의 오류 내용을 내보내지 않고 코드만 알린다`() {
                // given: 예외의 메시지에는 클래스 이름 같은 안쪽 사정이 들어 있다
                val internal = "Cannot deserialize value of type `java.time.LocalDate` from String"
                val exception = HttpMessageNotReadableException(internal, RuntimeException(internal), mockk<HttpInputMessage>())

                // when
                val response = handler.handleUnreadable(exception)

                // then
                assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
                assertThat(response.body?.code).isEqualTo("UNREADABLE_REQUEST")
                assertThat(response.body?.details).isEmpty()
                assertThat(response.body?.message).doesNotContain("LocalDate", "deserialize")
            }
        }
    }
}
