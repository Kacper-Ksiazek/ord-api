package com.ord.controllers.bases

import net.datafaker.Faker
import com.ord.config.properties.SessionProperties
import com.ord.core.auth.api.requests.dto.OtpVerifyDto
import com.ord.core.auth.models.OtpCodeEntity
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.ai_provider_usage.models.AiProvider
import com.ord.core.ai_provider_usage.models.AiProviderUsageEntity
import com.ord.core.ai_provider_usage.models.AiUsageUnitType
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.shared.prompts.AvailableAIModels
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.LanguageProficiencyEntity
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.core.user.model.UserDTO
import com.ord.core.user.model.UserEntity
import com.ord.shared.utils.EnumUtils.getRandomValue
import com.ord.testconfig.PendingAiProviderUsageSaves
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.math.BigDecimal
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.http.MediaType
import org.springframework.http.ResponseCookie
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Base for controller integration tests. Every user created through [mockAuthenticatedUser],
 * [mockAuthenticatedUserWithUninitializedAccount] or [seedOtherUser] is deleted by
 * [DeleteCreatedUsersExtension] when the test (or the `PER_CLASS` class) that created it ends,
 * which removes the user's data via `ON DELETE CASCADE`. Never `deleteAll()` a table: test classes
 * share one database and may run in parallel.
 */
@ExtendWith(DeleteCreatedUsersExtension::class)
abstract class ControllerTestBase(
    val webClient: WebTestClient,
    val sessionProperties: SessionProperties,
    val languageProficiencyRepository: LanguageProficiencyRepository,
    val userRepository: UserRepository,
    val otpCodeRepository: OtpCodeRepository,
    val passwordEncoder: PasswordEncoder,
    val aiProviderUsageRepository: AiProviderUsageRepository,
) : TestcontainersConfig() {
    val faker = Faker()

    private val createdUserIds = ConcurrentLinkedQueue<UUID>()

    /** Deletes the users created by this instance; their data goes with them through `ON DELETE CASCADE`. */
    fun deleteCreatedUsers() {
        val ids = generateSequence { createdUserIds.poll() }.toList()
        if (ids.isNotEmpty()) {
            userRepository.deleteAllById(ids).block()
        }
    }

    /** Persists a user that is not logged in (e.g. the owner of data the tested user must not see). */
    fun seedOtherUser(): UserEntity {
        val user = userRepository.save(
            UserEntity(
                name = faker.name().fullName(),
                email = "other-${UUID.randomUUID()}@example.com",
                nativeLanguage = LanguageName::class.getRandomValue(),
                selectedLearningLanguage = LanguageName::class.getRandomValue(),
            )
        ).block()!!
        createdUserIds.add(user.id!!)
        return user
    }

    fun mockAuthenticatedUser(
        email: String = "test-${UUID.randomUUID()}@example.com",
        nativeLanguage: LanguageName = LanguageName.ENGLISH,
        languages: Map<LanguageName, LanguageProficiencyLevel> = mapOf(
            LanguageName.ENGLISH to LanguageProficiencyLevel.C1
        )
    ): MockedAuthenticatedUser {
        // Step 1: Create user in database
        val savedUser = userRepository.save(
            UserEntity(
                name = "Test User",
                email = email,
                nativeLanguage = nativeLanguage,
                selectedLearningLanguage = languages.keys.firstOrNull(),
                isAccountInitialized = true
            )
        ).block()!!
        createdUserIds.add(savedUser.id!!)

        // Step 2: Mock OTP code directly in database (faster than requesting)
        otpCodeRepository.save(
            OtpCodeEntity(
                code = passwordEncoder.encode("000000")!!,
                expiresAt = Instant.now().plusSeconds(600), // 10 minutes
                userEmail = email
            )
        ).block()

        // Step 3: Verify OTP (code is "000000")
        val response = webClient
            .post()
            .uri("/api/v1/auth/otp-verify")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                OtpVerifyDto(
                    email = email,
                    code = "000000"
                )
            )
            .exchange()
            .expectBody(UserDTO::class.java)
            .returnResult()

        val authCookie: ResponseCookie = response.responseCookies[sessionProperties.cookieName]?.firstOrNull() ?: run {
            throw IllegalStateException("Failed to get the auth cookie from the response")
        }

        val userId = response.responseBody!!.id

        // Step 4: Create language proficiencies
        languageProficiencyRepository
            .saveAll(
                languages.map { (language, level) ->
                    LanguageProficiencyEntity(
                        userId = userId,
                        language = language,
                        level = level,
                        translateTo = LanguageName.ENGLISH,
                        generativeContentLanguage = language,
                    )
                }
            )
            .collectList()
            .block()

        return MockedAuthenticatedUser(
            token = authCookie.value,
            userInfo = response.responseBody!!,
            authCookie = authCookie,
            email = email
        )
    }

    fun mockAuthenticatedUserWithUninitializedAccount(
        email: String = "test-${UUID.randomUUID()}@example.com"
    ): MockedAuthenticatedUser {
        // Step 1: Create user in database with uninitialized account
        val savedUser = userRepository.save(
            UserEntity(
                name = "",
                email = email,
                nativeLanguage = null,
                selectedLearningLanguage = null,
                isAccountInitialized = false
            )
        ).block()!!
        createdUserIds.add(savedUser.id!!)

        // Step 2: Mock OTP code directly in database (faster than requesting)
        otpCodeRepository.save(
            OtpCodeEntity(
                code = passwordEncoder.encode("000000")!!,
                expiresAt = Instant.now().plusSeconds(600), // 10 minutes
                userEmail = email
            )
        ).block()

        // Step 3: Verify OTP (code is "000000")
        val response = webClient
            .post()
            .uri("/api/v1/auth/otp-verify")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                OtpVerifyDto(
                    email = email,
                    code = "000000"
                )
            )
            .exchange()
            .expectBody(UserDTO::class.java)
            .returnResult()

        val authCookie: ResponseCookie = response.responseCookies[sessionProperties.cookieName]?.firstOrNull() ?: run {
            throw IllegalStateException("Failed to get the auth cookie from the response")
        }

        return MockedAuthenticatedUser(
            token = authCookie.value,
            userInfo = response.responseBody!!,
            authCookie = authCookie,
            email = email
        )
    }

    fun assertAiProviderUsageLogCreated(userId: UUID, operationType: String) {
        // Wait for async token usage save to complete (with retry logic)
        var tokenUsage: AiProviderUsageEntity? = null
        var attempts = 0
        val maxAttempts = 10

        while (tokenUsage == null && attempts < maxAttempts) {
            tokenUsage = aiProviderUsageRepository
                .findAllByUserId(userId)
                .collectList()
                .block()!!
                .find { it.operationType == operationType }

            if (tokenUsage == null) {
                Thread.sleep(100) // Wait 100ms before retry
                attempts++
            }
        }

        tokenUsage shouldNotBe null
        tokenUsage!!.apply {
            inputUnits shouldBeGreaterThan 0
            estimatedPrice shouldBeGreaterThan BigDecimal.ZERO

            when (unitType) {
                AiUsageUnitType.TOKENS -> {
                    provider shouldBe AiProvider.OPENAI
                    outputUnits shouldBeGreaterThan 0
                    model shouldBe AvailableAIModels.DEFAULT.model
                }
                AiUsageUnitType.CHARACTERS -> {
                    provider shouldBe AiProvider.ELEVENLABS
                    outputUnits shouldBe 0
                    voiceId shouldNotBe null
                }
            }
        }
    }

    /** Asserts that an intentionally untracked AI operation left no usage row (waits for in-flight async saves). */
    fun assertAiProviderUsageLogNotCreated(userId: UUID, operationType: String) {
        PendingAiProviderUsageSaves.awaitNoneInFlight(userId)

        val usage = aiProviderUsageRepository
            .findAllByUserId(userId)
            .collectList()
            .block()!!
            .filter { it.operationType == operationType }

        usage shouldBe emptyList()
    }
}
