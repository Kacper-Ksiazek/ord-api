package com.ord.architecture

import com.ord.core.auth.annotations.AuthenticatedUser
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.web.server.ServerWebExchange

@DisplayName("- Architecture: OpenAPI contract annotations")
class TestApiContractRules {

    private val routes = ControllerRoutes.all

    @Test
    @DisplayName("Every endpoint is documented with @Operation and @ApiResponses")
    fun endpointsAreDocumented() {
        routes.shouldNotBeEmpty()
        val known = KnownViolations(
            "POST /api/v1/words/ai/fill-gaps",
        )

        val undocumented = routes
            .filterNot { route ->
                route.handler.isAnnotationPresent(Operation::class.java) &&
                    (route.handler.isAnnotationPresent(ApiResponses::class.java) ||
                        route.handler.isAnnotationPresent(ApiResponse::class.java))
            }
            .filterNot { known.isKnown("${it.httpMethod} ${it.path}") }

        withClue("Endpoints without @Operation + @ApiResponses (${AiRule.DOCUMENT_ENDPOINTS.because})") {
            undocumented.map { it.toString() }.shouldBeEmpty()
        }
        known.shouldHaveNoStaleEntries(AiRule.DOCUMENT_ENDPOINTS)
    }

    @Test
    @DisplayName("@AuthenticatedUser and ServerWebExchange parameters are hidden from the spec")
    fun injectedParametersAreHidden() {
        val visibleInjectedParameters = routes.map { it.handler }.distinct().flatMap { handler ->
            handler.parameters
                .filter { it.isAnnotationPresent(AuthenticatedUser::class.java) || it.type == ServerWebExchange::class.java }
                .filterNot { it.getAnnotation(Parameter::class.java)?.hidden == true }
                .map { "${handler.declaringClass.simpleName}.${handler.name}(${it.type.simpleName})" }
        }

        withClue("Injected parameters without @Parameter(hidden = true) (${AiRule.HIDE_INJECTED_PARAMS.because})") {
            visibleInjectedParameters.shouldBeEmpty()
        }
    }
}
