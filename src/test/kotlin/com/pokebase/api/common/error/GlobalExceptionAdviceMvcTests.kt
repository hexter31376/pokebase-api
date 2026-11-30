package com.pokebase.api.common.error

import com.pokebase.api.common.code.CommonErrorCode
import com.pokebase.api.common.exception.BusinessException
import com.pokebase.api.common.exception.GlobalExceptionAdvice
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import jakarta.validation.constraints.Min
import kotlin.test.Test

@WebMvcTest(controllers = [ExceptionAdviceTestController::class])
@Import(GlobalExceptionAdvice::class)
class GlobalExceptionAdviceMvcTests @Autowired constructor(
    private val mockMvc: MockMvc,
) {

    @Test
    fun `maps missing parameter into invalid request`() {
        mockMvc.perform(get("/exception-test/conversion"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error.code").value("COMMON_001"))
    }

    @Test
    fun `returns no body when response media type is unacceptable`() {
        mockMvc.perform(get("/exception-test/conversion").param("value", "1").accept(MediaType.IMAGE_PNG))
            .andExpect(status().isNotAcceptable)
            .andExpect(content().string(""))
    }

    @Test
    fun `maps business exception through MVC advice`() {
        mockMvc.perform(get("/exception-test/business"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error.code").value("COMMON_002"))
    }

    @Test
    fun `maps request conversion errors through MVC advice`() {
        mockMvc.perform(
            get("/exception-test/conversion")
                .param("value", "not-a-number")
                .accept(MediaType.APPLICATION_JSON),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("COMMON_001"))
    }

    @Test
    fun `preserves method not allowed status and response headers`() {
        mockMvc.perform(post("/exception-test/conversion"))
            .andExpect(status().isMethodNotAllowed)
            .andExpect(header().string("Allow", containsString("GET")))
            .andExpect(jsonPath("$.error.code").value("COMMON_003"))
    }

    @Test
    fun `maps MVC method validation errors into field details`() {
        mockMvc.perform(get("/exception-test/minimum").param("value", "0"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error.code").value("COMMON_001"))
            .andExpect(jsonPath("$.error.fields.length()").value(1))
    }

    @Test
    fun `maps server MVC status to matching server error code`() {
        mockMvc.perform(get("/exception-test/unavailable"))
            .andExpect(status().isServiceUnavailable)
            .andExpect(jsonPath("$.error.code").value("SERVER_002"))
    }

    @Test
    fun `returns sanitized common response for unexpected MVC exception`() {
        mockMvc.perform(get("/exception-test/unexpected"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("SERVER_001"))
            .andExpect(content().string(not(containsString("private details"))))
    }
}

@RestController
class ExceptionAdviceTestController {

    @GetMapping("/exception-test/business")
    fun business(): Nothing = throw BusinessException(
        CommonErrorCode.RESOURCE_NOT_FOUND,
    )


    @GetMapping("/exception-test/conversion")
    fun conversion(@RequestParam value: Int): Int = value

    @GetMapping("/exception-test/unexpected")
    fun unexpected(): Nothing = throw IllegalStateException("private details")

    @GetMapping("/exception-test/minimum")
    fun minimum(@RequestParam @Min(1) value: Int): Int = value

    @GetMapping("/exception-test/unavailable")
    fun unavailable(): Nothing = throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
}
