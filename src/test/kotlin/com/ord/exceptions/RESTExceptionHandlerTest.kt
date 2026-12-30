package com.ord.exceptions

import com.ord.exceptions.REST.BadGatewayException
import com.ord.exceptions.REST.InternalServerError
import com.ord.exceptions.REST.UnauthorizedException
import com.ord.exceptions.handlers.RESTExceptionHandler
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.env.MockEnvironment
import org.springframework.web.server.ResponseStatusException

@DisplayName("RESTExceptionHandler")
class RESTExceptionHandlerTest {
    private val handler = RESTExceptionHandler(MockEnvironment().apply { setActiveProfiles("test") })

    @Test
    fun `hides the details of an unexpected exception`() {
        val response = handler.handleUncaughtException(
            IllegalStateException("smtp password missing", RuntimeException("cause"))
        )

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
        assertEquals(RESTExceptionHandler.INTERNAL_ERROR_MESSAGE, response.body?.message)
    }

    @Test
    fun `hides the message of server errors we throw ourselves`() {
        val internal = handler.handleException(InternalServerError("select * from users"))
        val upstream = handler.handleException(BadGatewayException("OpenAI request failed with status 401: {key}"))
        val framework = handler.handleResponseStatusException(
            ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "pool exhausted")
        )

        assertEquals(RESTExceptionHandler.INTERNAL_ERROR_MESSAGE, internal.body?.message)
        assertEquals(HttpStatus.BAD_GATEWAY, upstream.statusCode)
        assertEquals(RESTExceptionHandler.SERVICE_UNAVAILABLE_MESSAGE, upstream.body?.message)
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, framework.statusCode)
        assertEquals(RESTExceptionHandler.SERVICE_UNAVAILABLE_MESSAGE, framework.body?.message)
    }

    @Test
    fun `keeps the message of errors the client can fix`() {
        val response = handler.handleException(UnauthorizedException("Invalid OTP code"))

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals("Invalid OTP code", response.body?.message)
    }
}
