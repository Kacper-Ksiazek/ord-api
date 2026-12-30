package com.ord.config

import com.fasterxml.jackson.annotation.JsonValue
import com.ord.config.properties.SessionProperties
import com.ord.shared.annotations.ExportToOpenAPI
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Contact
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.info.License
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.servers.Server
import io.swagger.v3.oas.models.tags.Tag
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.context.annotation.Configuration
import org.springframework.core.type.filter.AnnotationTypeFilter
import org.springframework.core.type.filter.AssignableTypeFilter

@Configuration
class OpenApiConfig(
    private val sessionProperties: SessionProperties,
) {

    @Bean
    fun customOpenAPI(): OpenAPI {
        return OpenAPI()
            .info(
                Info()
                    .title("ORD API - Language Learning Platform")
                    .version("0.1.0")
                    .description(
                        """
                        # ORD API Documentation

                        RESTful API for a comprehensive language learning platform with AI-powered features.

                        ---

                        ## 📚 API Domains

                        | Domain | Description | Endpoints & Features |
                        |--------|-------------|----------------------|
                        | **1. Core** | Foundation services for user management and authentication | • **Authentication** - OTP-based email authentication with HttpOnly session cookies<br>• **Users** - User profile management and account initialization<br>• **Language Proficiencies** - Multi-language support with proficiency tracking |
                        | **2. Words** | Comprehensive vocabulary management with AI assistance | • **CRUD** - Create, read, update, and delete vocabulary words<br>• **AI Generation** - AI-powered word generation and enhancement<br>• **Details** - Detailed word information including examples and usage |
                        | **3. Games** | Interactive learning games with various difficulty levels | • **General** - Start, cancel, and manage game sessions<br>• **Words Typing** - Type words quickly to improve recall and speed<br>• **Crossword** - Solve crossword puzzles with learned vocabulary<br>• **Sentences Writing** - Practice writing sentences using target words<br>• **Conversation Round** - Practice mistakes and phrases from one conversation |
                        | **4. Conversations** | AI-powered conversation practice with various scenarios | • **Management** - Create conversations, suggest topics, generate AI interlocutors<br>• **Ongoing Sessions** - Send messages, get AI responses, review user messages |
                        | **5. Utility** | System utilities and health monitoring | • **Health Check** - Monitor application and database health status<br>• **AI Demo** - Test and demonstrate AI provider functionality |

                        ---

                        ## 🔐 Authentication

                        Most endpoints require a session cookie. To get started:

                        1. **Request OTP** → `POST /api/v1/auth/otp-request` with your email
                        2. **Verify OTP** → `POST /api/v1/auth/otp-verify` with the 6-digit code from email
                        3. **Use API** → an opaque session token is stored in the `AUTH-TOKEN` HttpOnly cookie (sent automatically by browsers and HTTP clients with cookie jar support)

                        **Swagger UI:** After otp-verify in the same browser session, authenticated requests work automatically. To set the cookie manually, click **Authorize** and enter the raw session token (no `Bearer` prefix).

                        **HTTP clients (Bruno, curl):** Run otp-verify first; the `AUTH-TOKEN` cookie is stored in the client cookie jar (`curl -c/-b`).
                        """.trimIndent()
                    )
                    .contact(
                        Contact()
                            .name("ORD API Team")
                            .email("support@ord-api.com")
                    )
                    .license(
                        License()
                            .name("MIT License")
                            .url("https://opensource.org/licenses/MIT")
                    )
            )
            .servers(
                listOf(
                    Server()
                        .url("http://localhost:8080")
                        .description("Development Server"),
                    Server()
                        .url("https://api.ord-platform.com")
                        .description("Production Server")
                )
            )
            .components(
                Components()
                    .addSecuritySchemes(
                        OpenApiSecurity.AUTH_COOKIE,
                        SecurityScheme()
                            .type(SecurityScheme.Type.APIKEY)
                            .`in`(SecurityScheme.In.COOKIE)
                            .name(sessionProperties.cookieName)
                            .description(
                                "HttpOnly opaque session cookie set by POST /api/v1/auth/otp-verify. " +
                                    "Sent automatically by browsers and HTTP clients with cookie jar support."
                            )
                    )
            )
            .tags(
                listOf(
                    // 1. Core Domain
                    Tag()
                        .name("1. Core: Authentication")
                        .description("OTP-based authentication endpoints for user login and logout"),
                    Tag()
                        .name("1. Core: Language Proficiencies")
                        .description("Manage user's language learning proficiencies and levels"),
                    Tag()
                        .name("1. Core: Users")
                        .description("User profile management and account initialization"),

                    // 2. Words Domain
                    Tag()
                        .name("2. Words: AI Generation")
                        .description("AI-powered word generation and enhancement"),
                    Tag()
                        .name("2. Words: CRUD")
                        .description("Create, read, update, and delete vocabulary words"),
                    Tag()
                        .name("2. Words: Details")
                        .description("Detailed word information including examples and usage"),

                    // 3. Games Domain
                    Tag()
                        .name("3. Games: General")
                        .description("General game management endpoints"),
                    Tag()
                        .name("3. Games: Conversation Round")
                        .description("Short practice round built from one conversation"),
                    Tag()
                        .name("3. Games: Crossword")
                        .description("Crossword puzzle game variant endpoints"),
                    Tag()
                        .name("3. Games: Sentences Writing")
                        .description("Sentence writing game variant endpoints"),
                    Tag()
                        .name("3. Games: Words Typing")
                        .description("Word typing game variant endpoints"),

                    // 4. Conversations Domain
                    Tag()
                        .name("4. Conversations: Management")
                        .description("AI-powered conversation practice with various scenarios and tones"),
                    Tag()
                        .name("4. Conversations: Ongoing Sessions")
                        .description("Manage ongoing conversation sessions and messages"),

                    // 5. Utility
                    Tag()
                        .name("5. Utility: AI Demo")
                        .description("AI provider testing and demonstration endpoints"),
                    Tag()
                        .name("5. Utility: Health Check")
                        .description("Application health and status monitoring"),
                    Tag()
                        .name("6. Progress")
                        .description("XP, streak, word mastery, daily and weekly goals, and the activity feed")
                )
            )
    }

    /**
     * Automatically scans and registers enum classes marked with @ExportToOpenAPI as reusable OpenAPI schemas.
     *
     * This uses an OPT-IN approach for security reasons:
     * - Only enums explicitly annotated with @ExportToOpenAPI will be exported
     * - Prevents accidental exposure of internal/sensitive enums
     * - Ensures that enums are exported as separate union types when generating TypeScript types
     *   using tools like openapi-typescript, instead of being inlined in DTOs
     *
     * @see ExportToOpenAPI
     */
    @Bean
    fun enumSchemaCustomizer(): OpenApiCustomizer {
        return OpenApiCustomizer { openApi ->
            try {
                // Scan for enum classes annotated with @ExportToOpenAPI
                val enumClasses = scanForExportableEnumClasses("com.ord")

                // Ensure components and schemas are initialized
                if (openApi.components == null) {
                    openApi.components = Components()
                }
                if (openApi.components.schemas == null) {
                    openApi.components.schemas = mutableMapOf()
                }

                // Register each enum as a schema
                enumClasses.forEach { enumClass ->
                    registerEnumSchema(openApi, enumClass)
                }

                println("✅ Successfully registered ${enumClasses.size} enum schemas in OpenAPI specification (opt-in via @ExportToOpenAPI)")
            } catch (e: Exception) {
                println("⚠️  Warning: Failed to register enum schemas: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    /**
     * Scans the classpath for enum classes marked with @ExportToOpenAPI annotation.
     * This implements an opt-in security model where only explicitly marked enums are exported.
     */
    private fun scanForExportableEnumClasses(basePackage: String): List<Class<out Enum<*>>> {
        val scanner = ClassPathScanningCandidateComponentProvider(false)

        // Only include enums that have the @ExportToOpenAPI annotation
        scanner.addIncludeFilter(AnnotationTypeFilter(ExportToOpenAPI::class.java))

        // Additionally filter for Enum types to ensure type safety
        scanner.addIncludeFilter(AssignableTypeFilter(Enum::class.java))

        val enumClasses = mutableListOf<Class<out Enum<*>>>()

        scanner.findCandidateComponents(basePackage).forEach { beanDefinition ->
            try {
                @Suppress("UNCHECKED_CAST")
                val clazz = Class.forName(beanDefinition.beanClassName) as Class<out Enum<*>>

                // Double-check that the class has the annotation (defense in depth)
                if (clazz.isAnnotationPresent(ExportToOpenAPI::class.java)) {
                    enumClasses.add(clazz)
                }
            } catch (e: Exception) {
                println("⚠️  Warning: Could not load enum class ${beanDefinition.beanClassName}: ${e.message}")
            }
        }

        return enumClasses
    }

    /**
     * Registers a single enum class as a schema in the OpenAPI specification.
     */
    private fun registerEnumSchema(openApi: OpenAPI, enumClass: Class<out Enum<*>>) {
        val schemaName = enumClass.simpleName

        // Skip if already registered to avoid duplicates
        if (openApi.components.schemas?.containsKey(schemaName) == true) {
            return
        }

        val enumValues = openApiEnumWireValues(enumClass)

        // Extract description from @Schema annotation if present
        val description = enumClass.getAnnotation(Schema::class.java)?.description

        // Create the schema
        val schema = StringSchema().apply {
            enum = enumValues
            if (description != null && description.isNotBlank()) {
                this.description = description
            }
        }

        // Register the schema
        openApi.components.addSchemas(schemaName, schema)
    }

    /**
     * OpenAPI enum values must match Jackson wire format (e.g. `@JsonValue` on [UiLocale]).
     */
    private fun openApiEnumWireValues(enumClass: Class<out Enum<*>>): List<String> {
        val enumConstants = enumClass.enumConstants
        val jsonValueMethod =
            enumClass.declaredMethods
                .filter { it.parameterCount == 0 }
                .firstOrNull { it.isAnnotationPresent(JsonValue::class.java) }

        if (jsonValueMethod == null) {
            return enumConstants.map { it.name }
        }

        return enumConstants.map { constant ->
            jsonValueMethod.invoke(constant)?.toString() ?: constant.name
        }
    }
}