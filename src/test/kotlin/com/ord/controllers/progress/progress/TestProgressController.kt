package com.ord.controllers.progress.progress

import com.ord.config.ProgressConfig
import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.core.user.api.requests.UpdateTimezoneRequest
import com.ord.core.word.api.crud.requests.dto.CreateWordRequest
import com.ord.core.word.models.word.enums.WordType
import com.ord.features.progress.model.enums.AchievementDefinition
import com.ord.features.progress.model.enums.ActivityEventKind
import com.ord.features.progress.service.ProgressService
import com.ord.testing_utils.api.clients.ProgressAPIClient
import com.ord.testing_utils.api.clients.UsersAPIClient
import com.ord.testing_utils.api.clients.WordsAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.LocalDate
import java.time.ZoneId
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

@DisplayName("- ProgressController")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class TestProgressController @Autowired constructor(
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository,
    private val progressService: ProgressService,
) : ControllerTestBase(
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository,
) {
    private val progressAPIClient = ProgressAPIClient(webClient)
    private val wordsAPIClient = WordsAPIClient(webClient)
    private val usersAPIClient = UsersAPIClient(webClient)

    private val learningLanguage = LanguageName.ENGLISH

    private fun addWords(user: MockedAuthenticatedUser, amount: Int) {
        repeat(amount) { index ->
            val response = wordsAPIClient.createWord(
                CreateWordRequest(
                    type = WordType.NOUN,
                    sourceWord = "word-${UUID.randomUUID()}-$index",
                    translation = "translation-$index",
                    definition = "definition-$index",
                    language = learningLanguage,
                ),
                user = user,
            )
            response.status shouldBe HttpStatus.CREATED
        }
    }

    @Nested
    @DisplayName("[GET] /api/v1/progress/overview")
    inner class GetOverview {

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - anonymous user cannot read the overview`() {
                progressAPIClient.getOverview(user = null).status shouldBe HttpStatus.UNAUTHORIZED
            }
        }

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - everything is zero when no learning language is selected`() {
                val user = mockAuthenticatedUser(languages = mapOf())

                val response = progressAPIClient.getOverview(user = user)

                response.status shouldBe HttpStatus.OK
                val body = response.body.shouldNotBeNull()
                body.xp.total shouldBe 0
                body.xp.level shouldBe 1
                body.streak.current shouldBe 0
                body.streak.activeToday shouldBe false
                body.mastery.distribution shouldBe List(6) { 0 }
                body.achievements shouldHaveSize AchievementDefinition.entries.size
                body.achievements.forEach { it.progress shouldBe 0 }
            }

            @Test
            fun `200 - streak sparkline covers the last 14 days ending today`() {
                val user = mockAuthenticatedUser()

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()

                body.streak.lastDays shouldHaveSize ProgressConfig.STREAK_WINDOW_DAYS
                body.streak.lastDays.last().date shouldBe LocalDate.now(ZoneId.of("UTC")).toString()
            }

            @Test
            fun `200 - a new word is level 0, due today, and moves the add goal but pays no XP`() {
                val user = mockAuthenticatedUser()
                addWords(user, amount = 1)

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()

                body.mastery.distribution shouldBe listOf(1, 0, 0, 0, 0, 0)
                body.mastery.dueToday shouldBe 1
                body.mastery.masteredTotal shouldBe 0
                body.xp.total shouldBe 0
                body.streak.activeToday shouldBe false

                val addGoal = body.achievements.first { it.code == AchievementDefinition.WORDS_ADDED_DAILY_10.name }
                addGoal.progress shouldBe 1
                addGoal.target shouldBe 10
                addGoal.unlockedAt shouldBe null
            }

            @Test
            fun `200 - adding enough words unlocks the daily goal once and pays its bonus`() {
                val user = mockAuthenticatedUser()
                val goal = AchievementDefinition.WORDS_ADDED_DAILY_10

                addWords(user, amount = goal.target + 2)

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()

                val unlocked = body.achievements.first { it.code == goal.name }
                unlocked.progress shouldBe goal.target
                unlocked.unlockedAt.shouldNotBeNull()

                body.xp.total shouldBe goal.xpBonus
                body.xp.today shouldBe goal.xpBonus
                body.streak.activeToday shouldBe true
                body.streak.current shouldBe 1
                body.streak.lastDays.last().xp shouldBe goal.xpBonus
            }

            @Test
            fun `200 - deleted words do not count towards the add goal`() {
                val user = mockAuthenticatedUser()
                val goal = AchievementDefinition.WORDS_ADDED_DAILY_10

                repeat(goal.target) { index ->
                    val created = wordsAPIClient.createWord(
                        CreateWordRequest(
                            type = WordType.NOUN,
                            sourceWord = "temp-${UUID.randomUUID()}-$index",
                            translation = "translation",
                            definition = "definition",
                            language = learningLanguage,
                        ),
                        user = user,
                    ).body.shouldNotBeNull()

                    wordsAPIClient.deleteWord(created.id, user = user).status shouldBe HttpStatus.OK
                }

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()
                val addGoal = body.achievements.first { it.code == goal.name }

                addGoal.progress shouldBe 0
                addGoal.unlockedAt shouldBe null
                body.xp.total shouldBe 0
            }

            @Test
            fun `200 - parallel requests that cross the goal threshold still unlock it`() {
                val user = mockAuthenticatedUser()
                val goal = AchievementDefinition.WORDS_ADDED_DAILY_10
                addWords(user, amount = goal.target - 2)

                val executor = Executors.newFixedThreadPool(2)
                try {
                    List(2) { index ->
                        CompletableFuture.supplyAsync({
                            wordsAPIClient.createWord(
                                CreateWordRequest(
                                    type = WordType.NOUN,
                                    sourceWord = "parallel-${UUID.randomUUID()}-$index",
                                    translation = "translation",
                                    definition = "definition",
                                    language = learningLanguage,
                                ),
                                user = user,
                            ).status
                        }, executor)
                    }.map { it.get() }.forEach { it shouldBe HttpStatus.CREATED }
                } finally {
                    executor.shutdown()
                }

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()
                body.achievements.first { it.code == goal.name }.unlockedAt.shouldNotBeNull()
                body.xp.total shouldBe goal.xpBonus
            }

            @Test
            fun `200 - overview of one user does not include another user's progress`() {
                val busyUser = mockAuthenticatedUser()
                val otherUser = mockAuthenticatedUser()
                addWords(busyUser, amount = AchievementDefinition.WORDS_ADDED_DAILY_10.target)

                val body = progressAPIClient.getOverview(user = otherUser).body.shouldNotBeNull()

                body.xp.total shouldBe 0
                body.mastery.distribution shouldBe List(6) { 0 }
            }

            @Test
            fun `200 - mastering a word pays XP only once and counts towards the weekly total`() {
                val user = mockAuthenticatedUser()
                val wordId = UUID.randomUUID()

                repeat(2) {
                    progressService.recordWordMastered(
                        wordId = wordId,
                        userId = user.userInfo.id,
                        language = learningLanguage,
                        sourceWord = "serendipity",
                        reviews = 6,
                        days = 31,
                    ).block()
                }

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()

                body.xp.total shouldBe ProgressConfig.Xp.WORD_MASTERED
                body.mastery.masteredThisWeek shouldBe 1
                body.achievements.first { it.code == AchievementDefinition.WORDS_MASTERED_DAILY_10.name }
                    .progress shouldBe 1
            }

            @Test
            fun `200 - days are cut in the time zone of the user`() {
                val user = mockAuthenticatedUser()
                val zone = ZoneId.of("Pacific/Kiritimati")

                val updated = usersAPIClient.updateTimezone(UpdateTimezoneRequest(zone.id), user = user)
                updated.status shouldBe HttpStatus.OK

                val body = progressAPIClient.getOverview(user = user).body.shouldNotBeNull()

                body.streak.lastDays.last().date shouldBe LocalDate.now(zone).toString()
            }
        }
    }

    @Nested
    @DisplayName("[GET] /api/v1/progress/events")
    inner class GetEvents {

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - anonymous user cannot read the feed`() {
                progressAPIClient.getEvents(user = null).status shouldBe HttpStatus.UNAUTHORIZED
            }
        }

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - feed is empty for a user without activity`() {
                val user = mockAuthenticatedUser()

                val body = progressAPIClient.getEvents(user = user).body.shouldNotBeNull()

                body.data shouldHaveSize 0
                body.pagination.totalResults shouldBe 0
            }

            @Test
            fun `200 - words added on the same day are grouped into one feed item`() {
                val user = mockAuthenticatedUser()
                addWords(user, amount = 4)

                val body = progressAPIClient.getEvents(user = user).body.shouldNotBeNull()

                body.data shouldHaveSize 1
                body.data.first().let {
                    it.kind shouldBe ActivityEventKind.WORD_ADDED
                    it.xp shouldBe 0
                    (it.metadata["count"] as Number).toInt() shouldBe 4
                    (it.metadata["words"] as List<*>) shouldHaveSize 3
                }
            }

            @Test
            fun `200 - unlocked goal appears in the feed with its bonus, newest first`() {
                val user = mockAuthenticatedUser()
                val goal = AchievementDefinition.WORDS_ADDED_DAILY_10
                addWords(user, amount = goal.target)

                val body = progressAPIClient.getEvents(user = user).body.shouldNotBeNull()

                body.data shouldHaveSize 2
                body.data.first().let {
                    it.kind shouldBe ActivityEventKind.ACHIEVEMENT_UNLOCKED
                    it.xp shouldBe goal.xpBonus
                    it.metadata["code"] shouldBe goal.name
                }
            }

            @Test
            fun `200 - feed does not show words that were deleted`() {
                val user = mockAuthenticatedUser()
                val created = wordsAPIClient.createWord(
                    CreateWordRequest(
                        type = WordType.NOUN,
                        sourceWord = "gone-${UUID.randomUUID()}",
                        translation = "translation",
                        definition = "definition",
                        language = learningLanguage,
                    ),
                    user = user,
                ).body.shouldNotBeNull()
                wordsAPIClient.deleteWord(created.id, user = user).status shouldBe HttpStatus.OK

                val body = progressAPIClient.getEvents(user = user).body.shouldNotBeNull()

                body.data shouldHaveSize 0
            }

            @Test
            fun `200 - feed is paginated`() {
                val user = mockAuthenticatedUser()
                repeat(3) {
                    progressService.recordWordMastered(
                        wordId = UUID.randomUUID(),
                        userId = user.userInfo.id,
                        language = learningLanguage,
                        sourceWord = "word-$it",
                        reviews = 5,
                        days = 20,
                    ).block()
                }

                val firstPage = progressAPIClient.getEvents(user = user, page = 0, perPage = 2).body.shouldNotBeNull()
                val secondPage = progressAPIClient.getEvents(user = user, page = 1, perPage = 2).body.shouldNotBeNull()

                firstPage.data shouldHaveSize 2
                secondPage.data shouldHaveSize 1
                firstPage.pagination.totalResults shouldBe 3
                (firstPage.data + secondPage.data).map { it.id }.toSet() shouldHaveSize 3
            }

            @Test
            fun `200 - invalid pagination is clamped instead of failing`() {
                val user = mockAuthenticatedUser()

                val response = progressAPIClient.getEvents(user = user, page = -5, perPage = 100_000)

                response.status shouldBe HttpStatus.OK
                response.body.shouldNotBeNull().pagination.perPage shouldBe 100
            }

            @Test
            fun `200 - page far beyond the data returns an empty page instead of failing`() {
                val user = mockAuthenticatedUser()

                val response = progressAPIClient.getEvents(user = user, page = Int.MAX_VALUE, perPage = 100)

                response.status shouldBe HttpStatus.OK
                response.body.shouldNotBeNull().data shouldHaveSize 0
            }
        }
    }
}
