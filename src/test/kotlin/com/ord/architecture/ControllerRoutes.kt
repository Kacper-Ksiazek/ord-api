package com.ord.architecture

import com.ord.config.security.SecurityConfiguration
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.http.server.PathContainer
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.pattern.PathPattern
import org.springframework.web.util.pattern.PathPatternParser
import java.lang.reflect.Method

/** One HTTP route declared by a controller handler method, e.g. `GET /api/v1/words/{wordId}`. */
data class ControllerRoute(
    val httpMethod: String,
    val path: String,
    val handler: Method,
) {
    /** The path with every `{variable}` replaced by a sample segment, so it can be matched or requested. */
    val samplePath: String = path.replace(PATH_VARIABLE, SAMPLE_SEGMENT)

    override fun toString() = "$httpMethod $path (${handler.declaringClass.simpleName}.${handler.name})"

    companion object {
        private val PATH_VARIABLE = Regex("""\{[^}]+}""")

        /** A UUID, because most path variables are entity ids. */
        const val SAMPLE_SEGMENT = "00000000-0000-0000-0000-000000000000"
    }
}

/** Every route declared by the `@RestController` classes under `com.ord`, read from their annotations. */
object ControllerRoutes {
    val all: List<ControllerRoute> by lazy {
        ArchitectureClasses.main
            .filter { it.isAnnotatedWith(RestController::class.java) }
            .map { it.reflect() }
            .flatMap(::routesOf)
            .sortedBy { it.toString() }
    }

    private fun routesOf(controller: Class<*>): List<ControllerRoute> {
        val classPaths = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping::class.java)
            ?.path?.toList()?.ifEmpty { null }
            ?: listOf("")

        return controller.declaredMethods
            .filterNot { it.isSynthetic || it.isBridge }
            .flatMap { method ->
                val mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping::class.java)
                    ?: return@flatMap emptyList()
                val methodPaths = mapping.path.toList().ifEmpty { listOf("") }
                val httpMethods = mapping.method.map { it.name }.ifEmpty { listOf("ANY") }

                classPaths.flatMap { classPath ->
                    methodPaths.flatMap { methodPath ->
                        httpMethods.map { httpMethod ->
                            ControllerRoute(httpMethod, normalize(classPath + methodPath), method)
                        }
                    }
                }
            }
    }

    private fun normalize(path: String): String =
        path.replace(Regex("/+"), "/").let { if (it.length > 1) it.removeSuffix("/") else it }
}

/** `SecurityConfiguration`'s path lists, parsed the way Spring Security's `pathMatchers` parses them. */
object SecurityPaths {
    private val parser = PathPatternParser()

    val anonymous: List<PathPattern> = SecurityConfiguration.ANONYMOUS_PATHS.map(parser::parse)
    val authorized: List<PathPattern> = SecurityConfiguration.AUTHORIZED_PATHS.map(parser::parse)

    fun List<PathPattern>.matches(route: ControllerRoute): Boolean =
        any { it.matches(PathContainer.parsePath(route.samplePath)) }

    fun PathPattern.matchesAny(routes: List<ControllerRoute>): Boolean =
        routes.any { matches(PathContainer.parsePath(it.samplePath)) }
}
