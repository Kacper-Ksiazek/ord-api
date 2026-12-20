package com.ord.security

import com.ord.architecture.AiRule
import com.ord.architecture.ControllerRoute
import com.ord.architecture.ControllerRoutes
import com.ord.architecture.SecurityPaths
import com.ord.architecture.SecurityPaths.matches
import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.TestcontainersConfig
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotBeEmpty
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.context.ApplicationContext
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerMapping
import java.util.UUID

/**
 * Calls every protected route the running app registers, without a valid session, and expects 401.
 * Complements the static `com.ord.architecture.TestSecurityRouteRules` with the real filter chain.
 */
@DisplayName("- Security: protected routes reject requests without a valid session")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class TestSecurityRouteAccess @Autowired constructor(
    private val webClient: WebTestClient,
    private val sessionProperties: SessionProperties,
    private val applicationContext: ApplicationContext,
) : TestcontainersConfig() {

    /** Routes as Spring registered them, so the test sees exactly what the app serves. */
    private val liveRoutes: List<ControllerRoute> by lazy {
        applicationContext.getBeansOfType(RequestMappingHandlerMapping::class.java).values
            .flatMap { it.handlerMethods.entries }
            .filter { (_, handler) -> handler.beanType.name.startsWith("com.ord.") }
            .flatMap { (info, handler) ->
                info.patternsCondition.patterns.flatMap { pattern ->
                    info.methodsCondition.methods.map { method ->
                        ControllerRoute(method.name, pattern.patternString, handler.method)
                    }
                }
            }
            .sortedBy { it.toString() }
    }

    /** Every route that is not explicitly anonymous, so an unregistered route is covered as well. */
    private val protectedRoutes: List<ControllerRoute> by lazy {
        liveRoutes.filterNot { SecurityPaths.anonymous.matches(it) }
    }

    @Test
    @DisplayName("The routes read from annotations are the routes the app serves")
    fun staticRoutesMatchLiveRoutes() {
        liveRoutes.shouldNotBeEmpty()

        withClue("ControllerRoutes (used by the static security rules) drifted from the running app") {
            ControllerRoutes.all.map { "${it.httpMethod} ${it.path}" } shouldContainExactlyInAnyOrder
                liveRoutes.map { "${it.httpMethod} ${it.path.trimEnd('/').ifEmpty { "/" }}" }
        }
    }

    @Test
    @DisplayName("401 - every protected route without a session cookie")
    fun protectedRoutesRequireASession() {
        protectedRoutes.shouldNotBeEmpty()

        val notRejected = protectedRoutes.mapNotNull { route ->
            val status = request(route, sessionCookie = null)
            route.takeIf { status != HttpStatus.UNAUTHORIZED }?.let { "$it -> $status" }
        }

        withClue("Protected routes reachable without a session (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            notRejected.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("401 - every protected route with an unknown session cookie")
    fun protectedRoutesRejectUnknownSessions() {
        val unknownSession = UUID.randomUUID().toString()

        val notRejected = protectedRoutes.mapNotNull { route ->
            val status = request(route, sessionCookie = unknownSession)
            route.takeIf { status != HttpStatus.UNAUTHORIZED }?.let { "$it -> $status" }
        }

        withClue("Protected routes that accepted a forged session cookie (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            notRejected.shouldBeEmpty()
        }
    }

    private fun request(route: ControllerRoute, sessionCookie: String?): HttpStatus {
        val result = webClient
            .method(HttpMethod.valueOf(route.httpMethod))
            .uri(route.samplePath)
            .cookies { cookies -> sessionCookie?.let { cookies.add(sessionProperties.cookieName, it) } }
            .exchange()
            .returnResult(String::class.java)

        return HttpStatus.valueOf(result.status.value())
    }
}
