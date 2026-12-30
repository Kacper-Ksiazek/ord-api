package com.ord.controllers.users.users

import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.langugae_proficiency.model.LanguageProficiencyCompactDTO
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.core.user.api.requests.InitUserAccountRequest
import com.ord.core.user.api.requests.UpdateSelectedLearningLanguageRequest
import com.ord.core.user.api.requests.UpdateTimezoneRequest
import com.ord.testing_utils.api.clients.UsersAPIClient
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@DisplayName("- UsersController")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class TestUsersFacade @Autowired constructor(
    userRepository: UserRepository,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ControllerTestBase(
    webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    private val usersAPIClient = UsersAPIClient(webClient)

    @Nested
    @DisplayName("[GET] /api/v1/users/me - get information about the authenticated user")
    inner class MeTests {

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - me endpoint should return information about the authenticated user`() {
                val authenticatedUser = mockAuthenticatedUser()

                val response = usersAPIClient.me(
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
                response.body!!.email shouldBe authenticatedUser.email
                response.body.name shouldBe authenticatedUser.userInfo.name
                response.body.nativeLanguage shouldBe authenticatedUser.userInfo.nativeLanguage
                response.body.isAccountInitialized shouldBe true
            }

            @Test
            fun `200 - me endpoint should return selectedLearningLanguage when user has it set`() {
                val authenticatedUser = mockAuthenticatedUser(
                    nativeLanguage = LanguageName.POLISH
                )

                // Update user to have a selectedLearningLanguage
                val user = userRepository.findByEmail(authenticatedUser.email).block()!!
                user.selectedLearningLanguage = LanguageName.ENGLISH
                userRepository.save(user).block()

                val response = usersAPIClient.me(
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
                response.body!!.selectedLearningLanguage shouldBe LanguageName.ENGLISH
            }

            @Test
            fun `200 - me endpoint should return null selectedLearningLanguage when user has not set it`() {
                val authenticatedUser = mockAuthenticatedUser(
                    languages = mapOf()
                )

                val response = usersAPIClient.me(
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
                response.body!!.selectedLearningLanguage shouldBe null
            }

            @Test
            @DisplayName("200 - should allow GET /me without an origin")
            fun `200 - should allow GET me without an origin`() {
                val authenticatedUser = mockAuthenticatedUser()
                val client = UsersAPIClient(
                    webClient.mutate()
                        .defaultHeaders { headers -> headers.remove(HttpHeaders.ORIGIN) }
                        .build()
                )

                val response = client.me(user = authenticatedUser)

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
                response.body!!.email shouldBe authenticatedUser.email
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - me endpoint should return 401 for anonymous users`() {
                val response = usersAPIClient.me()

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            @DisplayName("403 - should reject GET /me from a disallowed origin")
            fun `403 - should reject GET me from a disallowed origin`() {
                // CSRF is mutations-only, but CorsWebFilter still rejects unknown Origins on GET.
                val authenticatedUser = mockAuthenticatedUser()
                val client = UsersAPIClient(
                    webClient.mutate()
                        .defaultHeaders { headers -> headers.set(HttpHeaders.ORIGIN, "https://evil.example") }
                        .build()
                )

                val response = client.me(user = authenticatedUser)

                response.status shouldBe HttpStatus.FORBIDDEN
            }
        }
    }

    @Nested
    @DisplayName("[PUT] /api/v1/users/me/timezone - update time zone")
    inner class UpdateTimezoneTests {

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - should store the time zone`() {
                val authenticatedUser = mockAuthenticatedUser()

                val response = usersAPIClient.updateTimezone(
                    body = UpdateTimezoneRequest("Europe/Warsaw"),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                userRepository.findById(authenticatedUser.userInfo.id).block()!!.timezone shouldBe "Europe/Warsaw"
                response.body!!.timezone shouldBe "Europe/Warsaw"
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - anonymous user cannot update the time zone`() {
                usersAPIClient.updateTimezone(UpdateTimezoneRequest("Europe/Warsaw")).status shouldBe
                    HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - unknown time zone is rejected and the old one stays`() {
                val authenticatedUser = mockAuthenticatedUser()

                val response = usersAPIClient.updateTimezone(
                    body = UpdateTimezoneRequest("Mars/Olympus_Mons"),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
                userRepository.findById(authenticatedUser.userInfo.id).block()!!.timezone shouldBe "UTC"
            }

            @ParameterizedTest
            @ValueSource(strings = ["UTC+2", "+02:00", "GMT-5", "EST", "europe/warsaw"])
            fun `400 - only region time zones are accepted, not offsets or aliases`(timezone: String) {
                val authenticatedUser = mockAuthenticatedUser()

                val response = usersAPIClient.updateTimezone(
                    body = UpdateTimezoneRequest(timezone),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
                userRepository.findById(authenticatedUser.userInfo.id).block()!!.timezone shouldBe "UTC"
            }

            @Test
            fun `400 - blank time zone is rejected`() {
                val authenticatedUser = mockAuthenticatedUser()

                usersAPIClient.updateTimezone(UpdateTimezoneRequest(" "), user = authenticatedUser).status shouldBe
                    HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[PUT] /api/v1/users/me/selected-learning-language - update learning language")
    inner class UpdateSelectedLearningLanguageTests {

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - persists selected learning language when user has proficiency`() {
                val authenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(
                        LanguageName.ENGLISH to LanguageProficiencyLevel.C1,
                        LanguageName.GERMAN to LanguageProficiencyLevel.B1,
                    )
                )

                val response = usersAPIClient.updateSelectedLearningLanguage(
                    body = UpdateSelectedLearningLanguageRequest(LanguageName.GERMAN),
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.body!!.selectedLearningLanguage shouldBe LanguageName.GERMAN
                userRepository.findById(authenticatedUser.userInfo.id).block()!!
                    .selectedLearningLanguage shouldBe LanguageName.GERMAN

                val meAfterReload = usersAPIClient.me(user = authenticatedUser)
                meAfterReload.body!!.selectedLearningLanguage shouldBe LanguageName.GERMAN
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - anonymous user cannot update learning language`() {
                usersAPIClient.updateSelectedLearningLanguage(
                    UpdateSelectedLearningLanguageRequest(LanguageName.ENGLISH),
                ).status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - rejects language without user proficiency`() {
                val authenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(LanguageName.ENGLISH to LanguageProficiencyLevel.C1),
                )

                val response = usersAPIClient.updateSelectedLearningLanguage(
                    body = UpdateSelectedLearningLanguageRequest(LanguageName.GERMAN),
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
                userRepository.findById(authenticatedUser.userInfo.id).block()!!
                    .selectedLearningLanguage shouldBe LanguageName.ENGLISH
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/users/init-account - initialize user account")
    inner class InitUserAccountTests {

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - should successfully initialize user account with basic information`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "John Doe",
                    nativeLanguage = LanguageName.POLISH,
                    selectedLearningLanguage = LanguageName.ENGLISH,
                    languageProficiencies = listOf(
                        LanguageProficiencyCompactDTO(
                            language = LanguageName.ENGLISH,
                            level = LanguageProficiencyLevel.B2,
                            translateTo = LanguageName.POLISH,
                            generativeContentLanguage = LanguageName.POLISH
                        )
                    )
                )

                val response = usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
            }

            @Test
            fun `200 - should update user fields correctly in database`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "Jane Smith",
                    nativeLanguage = LanguageName.ENGLISH,
                    selectedLearningLanguage = LanguageName.SPANISH,
                    languageProficiencies = emptyList()
                )

                val response = usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body!!.name shouldBe "Jane Smith"
                response.body.nativeLanguage shouldBe LanguageName.ENGLISH
                response.body.selectedLearningLanguage shouldBe LanguageName.SPANISH
                response.body.isAccountInitialized shouldBe true
            }

            @Test
            fun `200 - should persist user changes in database`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "Test User",
                    nativeLanguage = LanguageName.GERMAN,
                    selectedLearningLanguage = LanguageName.FRENCH,
                    languageProficiencies = emptyList()
                )

                usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                val user = userRepository.findByEmail(authenticatedUser.email).block()!!
                user.name shouldBe "Test User"
                user.nativeLanguage shouldBe LanguageName.GERMAN
                user.selectedLearningLanguage shouldBe LanguageName.FRENCH
                user.isAccountInitialized shouldBe true
            }

            @Test
            fun `200 - should save language proficiencies correctly`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "Polyglot User",
                    nativeLanguage = LanguageName.POLISH,
                    selectedLearningLanguage = LanguageName.ENGLISH,
                    languageProficiencies = listOf(
                        LanguageProficiencyCompactDTO(
                            language = LanguageName.ENGLISH,
                            level = LanguageProficiencyLevel.C1,
                            translateTo = LanguageName.POLISH,
                            generativeContentLanguage = LanguageName.POLISH
                        ),
                        LanguageProficiencyCompactDTO(
                            language = LanguageName.GERMAN,
                            level = LanguageProficiencyLevel.B1,
                            translateTo = LanguageName.POLISH,
                            generativeContentLanguage = LanguageName.POLISH
                        )
                    )
                )

                usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                val user = userRepository.findByEmail(authenticatedUser.email).block()!!
                val proficiencies = languageProficiencyRepository.findAllByUserId(user.id!!).collectList().block()!!

                proficiencies shouldHaveSize 2
                proficiencies.find { it.language == LanguageName.ENGLISH }!!.level shouldBe LanguageProficiencyLevel.C1
                proficiencies.find { it.language == LanguageName.GERMAN }!!.level shouldBe LanguageProficiencyLevel.B1
            }

            @Test
            fun `200 - should handle empty language proficiencies list`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "Minimal User",
                    nativeLanguage = LanguageName.ITALIAN,
                    selectedLearningLanguage = LanguageName.ENGLISH,
                    languageProficiencies = emptyList()
                )

                val response = usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                val user = userRepository.findByEmail(authenticatedUser.email).block()!!
                val proficiencies = languageProficiencyRepository.findAllByUserId(user.id!!).collectList().block()!!

                proficiencies shouldHaveSize 0
            }

            @Test
            fun `200 - should return updated user information in response`() {
                val authenticatedUser = mockAuthenticatedUserWithUninitializedAccount()

                val request = InitUserAccountRequest(
                    name = "Response Test",
                    nativeLanguage = LanguageName.POLISH,
                    selectedLearningLanguage = LanguageName.ENGLISH,
                    languageProficiencies = listOf(
                        LanguageProficiencyCompactDTO(
                            language = LanguageName.ENGLISH,
                            level = LanguageProficiencyLevel.A2,
                            translateTo = LanguageName.POLISH,
                            generativeContentLanguage = LanguageName.POLISH
                        )
                    )
                )

                val response = usersAPIClient.initUserAccount(
                    body = request,
                    user = authenticatedUser
                )

                response.body!!.email shouldBe authenticatedUser.email
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - should fail for anonymous users`() {
                val request = InitUserAccountRequest(
                    name = "Anonymous",
                    nativeLanguage = LanguageName.ENGLISH,
                    selectedLearningLanguage = LanguageName.SPANISH,
                    languageProficiencies = emptyList()
                )

                val response = usersAPIClient.initUserAccount(
                    body = request,
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }
        }
    }
}
