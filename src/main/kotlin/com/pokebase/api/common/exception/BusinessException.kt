package com.pokebase.api.common.exception

import com.pokebase.api.common.code.ErrorCode
import com.pokebase.api.common.web.FieldErrorDetail

open class BusinessException(
    val errorCode: ErrorCode,
    val fields: List<FieldErrorDetail> = emptyList(),
) : RuntimeException(errorCode.message)
