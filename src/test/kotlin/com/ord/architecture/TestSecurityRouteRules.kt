package com.ord.architecture

import com.ord.architecture.SecurityPaths.matches
import com.ord.architecture.SecurityPaths.matchesAny
import com.ord.core.auth.annotations.AuthenticatedUser
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Static checks of `SecurityConfiguration` against the controllers' routes. The runtime counterpart,
 * which calls every protected route without a session, is `com.ord.security.TestSecurityRouteAccess`.
 */
@DisplayName("- Architecture: security path registration")
class TestSecurityRouteRules {

    private val routes = ControllerRoutes.all

    @Test
    @DisplayName("Every route is registered as either anonymous or authorized")
    fun everyRouteIsRegistered() {
        val unregistered = routes.filterNot { SecurityPaths.anonymous.matches(it) || SecurityPaths.authorized.matches(it) }

        withClue("Routes missing from ANONYMOUS_PATHS / AUTHORIZED_PATHS (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            unregistered.map { it.toString() }.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("No route is registered as both anonymous and authorized")
    fun noRouteIsRegisteredTwice() {
        val ambiguous = routes.filter { SecurityPaths.anonymous.matches(it) && SecurityPaths.authorized.matches(it) }

        withClue("Routes matched by both path lists (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            ambiguous.map { it.toString() }.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("Every registered path pattern still matches a route")
    fun noStalePathPatterns() {
        val stale = (SecurityPaths.anonymous + SecurityPaths.authorized).filterNot { it.matchesAny(routes) }

        withClue("Path patterns that match no controller route (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            stale.map { it.patternString }.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("The anonymous surface is exactly the OTP login and the health check")
    fun anonymousSurfaceIsPinned() {
        val anonymousRoutes = routes.filter { SecurityPaths.anonymous.matches(it) }.map { "${it.httpMethod} ${it.path}" }

        // Making a route public is a security decision: extend this list in the same PR, on purpose.
        withClue("Anonymous routes changed (${AiRule.REGISTER_SECURITY_PATHS.because})") {
            anonymousRoutes shouldContainExactlyInAnyOrder EXPECTED_ANONYMOUS_ROUTES
        }
    }

    @Test
    @DisplayName("Anonymous routes never resolve an @AuthenticatedUser")
    fun anonymousRoutesHaveNoAuthenticatedUser() {
        val conflicting = routes.filter { SecurityPaths.anonymous.matches(it) && it.takesAuthenticatedUser() }

        withClue("Anonymous routes that declare @AuthenticatedUser (${AiRule.INJECT_AUTHENTICATED_USER.because})") {
            conflicting.map { it.toString() }.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("Authorized routes identify the caller with @AuthenticatedUser")
    fun authorizedRoutesTakeAuthenticatedUser() {
        val withoutUser = routes
            .filter { SecurityPaths.authorized.matches(it) && !it.takesAuthenticatedUser() }
            .filterNot { "${it.httpMethod} ${it.path}" in AUTHORIZED_ROUTES_WITHOUT_USER }

        withClue("Authorized routes without @AuthenticatedUser (${AiRule.INJECT_AUTHENTICATED_USER.because})") {
            withoutUser.map { it.toString() }.shouldBeEmpty()
        }
    }

    private fun ControllerRoute.takesAuthenticatedUser(): Boolean =
        handler.parameters.any { it.isAnnotationPresent(AuthenticatedUser::class.java) }

    companion object {
        private val EXPECTED_ANONYMOUS_ROUTES = listOf(
            "POST /api/v1/auth/otp-request",
            "POST /api/v1/auth/otp-verify",
            "GET /api/v1/health-check",
        )

        /** Logout only needs the session cookie from the exchange, which it deletes. */
        private val AUTHORIZED_ROUTES_WITHOUT_USER = setOf(
            "DELETE /api/v1/auth/logout",
        )
    }
}
