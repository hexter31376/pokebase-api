package com.pokebase.api.common.exception

import com.pokebase.api.common.code.CommonErrorCode
import com.pokebase.api.common.code.ErrorCode
import com.pokebase.api.common.code.ServerErrorCode
import com.pokebase.api.common.web.ApiError
import com.pokebase.api.common.web.CommonResponse
import com.pokebase.api.common.web.FieldErrorDetail
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.BindException
import org.springframework.validation.method.ParameterErrors
import org.springframework.web.ErrorResponseException
import org.springframework.web.HttpMediaTypeNotAcceptableException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.ServletRequestBindingException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.async.AsyncRequestNotUsableException
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.MultipartException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class GlobalExceptionAdvice {

    private val log = LoggerFactory.getLogger(GlobalExceptionAdvice::class.java)

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(e: BusinessException): ResponseEntity<CommonResponse<Unit>> {
        log.warn("비즈니스 예외 - code={}, message={}", e.errorCode.code, e.message)
        return failureResponse(e.errorCode, e.fields)
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(exception: Exception): ResponseEntity<CommonResponse<Unit>> {
        log.error("Unexpected API exception", exception)
        return failureResponse(ServerErrorCode.INTERNAL_SERVER_ERROR)
    }

    @ExceptionHandler(BindException::class)
    fun handleValidation(exception: BindException): ResponseEntity<CommonResponse<Unit>> {
        log.warn("요청 검증 실패 - {}", exception.javaClass.simpleName)
        return failureResponse(CommonErrorCode.INVALID_REQUEST, fieldErrorsFrom(exception))
    }

    @ExceptionHandler(
        ServletRequestBindingException::class,
        MissingServletRequestPartException::class,
        MethodArgumentTypeMismatchException::class,
        HttpMessageNotReadableException::class,
        MultipartException::class,
    )
    fun handleBadRequest(exception: Exception): ResponseEntity<CommonResponse<Unit>> {
        log.warn("잘못된 요청 - {}", exception.javaClass.simpleName)
        return failureResponse(CommonErrorCode.INVALID_REQUEST)
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(exception: HandlerMethodValidationException): ResponseEntity<CommonResponse<Unit>> =
        failureResponse(errorCodeFor(exception.statusCode), methodValidationErrorsFrom(exception))

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(exception: NoResourceFoundException): ResponseEntity<CommonResponse<Unit>> =
        failureResponse(CommonErrorCode.RESOURCE_NOT_FOUND)

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotSupported(
        exception: HttpRequestMethodNotSupportedException,
    ): ResponseEntity<CommonResponse<Unit>> =
        failureResponse(CommonErrorCode.METHOD_NOT_ALLOWED, headers = exception.headers)

    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun handleMediaTypeNotSupported(
        exception: HttpMediaTypeNotSupportedException,
    ): ResponseEntity<CommonResponse<Unit>> =
        failureResponse(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, headers = exception.headers)

    @ExceptionHandler(HttpMediaTypeNotAcceptableException::class)
    fun handleMediaTypeNotAcceptable(exception: HttpMediaTypeNotAcceptableException): ResponseEntity<Unit> =
        ResponseEntity.status(CommonErrorCode.NOT_ACCEPTABLE.status).build()

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleMaxUploadSize(exception: MaxUploadSizeExceededException): ResponseEntity<CommonResponse<Unit>> =
        failureResponse(CommonErrorCode.CONTENT_TOO_LARGE)

    @ExceptionHandler(AsyncRequestNotUsableException::class)
    fun handleClientDisconnected(exception: AsyncRequestNotUsableException): ResponseEntity<Unit>? {
        log.debug("클라이언트 연결이 종료되어 응답을 쓸 수 없습니다.")
        return null
    }

    @ExceptionHandler(ErrorResponseException::class)
    fun handleErrorResponse(exception: ErrorResponseException): ResponseEntity<CommonResponse<Unit>> =
        ResponseEntity.status(exception.statusCode)
            .headers(exception.headers)
            .body(CommonResponse.failure(ApiError.from(errorCodeFor(exception.statusCode))))

    private fun errorCodeFor(statusCode: HttpStatusCode): ErrorCode =
        (CommonErrorCode.entries + ServerErrorCode.entries)
            .firstOrNull { it.status.value() == statusCode.value() }
            ?: if (statusCode.is4xxClientError) {
                CommonErrorCode.INVALID_REQUEST
            } else {
                ServerErrorCode.INTERNAL_SERVER_ERROR
            }

    private fun fieldErrorsFrom(exception: BindException): List<FieldErrorDetail> =
        exception.bindingResult.fieldErrors.map {
            FieldErrorDetail(it.field, it.defaultMessage ?: CommonErrorCode.INVALID_REQUEST.message)
        }

    private fun methodValidationErrorsFrom(
        exception: HandlerMethodValidationException,
    ): List<FieldErrorDetail> = exception.parameterValidationResults.flatMapIndexed { index, result ->
        if (result is ParameterErrors) {
            result.fieldErrors.map {
                FieldErrorDetail(it.field, it.defaultMessage ?: CommonErrorCode.INVALID_REQUEST.message)
            }
        } else {
            result.resolvableErrors.map {
                FieldErrorDetail(
                    result.methodParameter.parameterName ?: "parameter[$index]",
                    it.defaultMessage ?: CommonErrorCode.INVALID_REQUEST.message,
                )
            }
        }
    } + exception.crossParameterValidationResults.map {
        FieldErrorDetail("parameters", it.defaultMessage ?: CommonErrorCode.INVALID_REQUEST.message)
    }

    private fun failureResponse(
        errorCode: ErrorCode,
        fields: List<FieldErrorDetail> = emptyList(),
        headers: HttpHeaders = HttpHeaders.EMPTY,
    ): ResponseEntity<CommonResponse<Unit>> =
        ResponseEntity.status(errorCode.status)
            .headers(headers)
            .body(CommonResponse.failure(ApiError.from(errorCode, fields)))
}
