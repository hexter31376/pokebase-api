package com.pokebase.api.common.error

import com.pokebase.api.common.code.CommonErrorCode
import com.pokebase.api.common.code.ServerErrorCode
import com.pokebase.api.common.exception.BusinessException
import com.pokebase.api.common.exception.GlobalExceptionAdvice
import com.pokebase.api.common.web.ApiError
import com.pokebase.api.common.web.FieldErrorDetail
import kotlin.test.Test
import kotlin.test.assertEquals

class GlobalExceptionAdviceTests {

    private val advice = GlobalExceptionAdvice()

    @Test
    fun `maps domain business exception to its error code`() {
        val exception = object : BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND) {}
        val response = advice.handleBusinessException(exception)

        assertEquals(404, response.statusCode.value())
        assertEquals(ApiError.from(CommonErrorCode.RESOURCE_NOT_FOUND), response.body?.error)
    }

    @Test
    fun `maps upload limit to content too large`() {
        val response = advice.handleMaxUploadSize(
            org.springframework.web.multipart.MaxUploadSizeExceededException(1024),
        )

        assertEquals(413, response.statusCode.value())
        assertEquals(ApiError.from(CommonErrorCode.CONTENT_TOO_LARGE), response.body?.error)
    }

    @Test
    fun `maps business exception into common failure response and matching HTTP status`() {
        val fieldErrors = listOf(FieldErrorDetail("page", "0 이상이어야 합니다."))
        val response = advice.handleBusinessException(BusinessException(CommonErrorCode.INVALID_REQUEST, fieldErrors))

        assertEquals(400, response.statusCode.value())
        assertEquals(false, response.body?.success)
        assertEquals(
            ApiError.from(CommonErrorCode.INVALID_REQUEST, fieldErrors),
            response.body?.error,
        )
    }

    @Test
    fun `hides unexpected exception details from client response`() {
        val response = advice.handleUnexpectedException(IllegalStateException("database details"))

        assertEquals(500, response.statusCode.value())
        assertEquals(false, response.body?.success)
        assertEquals(ApiError.from(ServerErrorCode.INTERNAL_SERVER_ERROR), response.body?.error)
    }
}
