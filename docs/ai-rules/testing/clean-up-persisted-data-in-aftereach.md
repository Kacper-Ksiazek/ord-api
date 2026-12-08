# Clean up only the users your test created

All tests share one Testcontainers Postgres instance and test classes run in parallel
(`src/test/resources/junit-platform.properties`), so a test may delete only its own data. Never
call `deleteAll()` on a repository: it wipes the rows of tests running at the same time and makes
them flaky.

Tests own data through users. Create users with `ControllerTestBase.mockAuthenticatedUser()`,
`mockAuthenticatedUserWithUninitializedAccount()` or `seedOtherUser()` (for "another user" in
ownership checks). The base class remembers their ids, and `DeleteCreatedUsersExtension` deletes
them after each test (after the whole class for `@TestInstance(PER_CLASS)` classes). Every
user-owned table references `users` with `ON DELETE CASCADE` (`ai_provider_usage` uses
`SET NULL`), so the user's words, banks, conversations, games and sessions go with it — no
per-repository `@AfterEach` is needed. A user created another way (e.g. through the signup
endpoint with a fixed email) is deleted by that test class itself, by its own id or email.

Assert on the test user's data (`findAllByUserId(user.id)`, filter by `user.id`), never on whole
tables. Data shared by all tests, such as Flyway-seeded rows, must not be changed; if a test has
to change it, guard every class that touches it with the same `@ResourceLock`.

## Good

```kotlin
@Test
fun `200 - should return user's conversations`() {
    val user = mockAuthenticatedUser() // deleted after the test, with its conversations
    createConversationEntity(userId = user.userInfo.id)

    val other = seedOtherUser()         // also deleted after the test
    createConversationEntity(userId = other.id!!)

    conversationRepository.findAllByUserId(user.userInfo.id).collectList().block()!! shouldHaveSize 1
}
```

## Bad

```kotlin
// Wipes the conversations of every test class running in parallel right now.
@AfterEach
fun cleanup() {
    conversationRepository.deleteAll().block()
}

// Counts rows of other tests too.
conversationRepository.count().block() shouldBe 1

// Untracked user: survives the test, and nothing deletes its data.
val other = userRepository.save(UserEntity(/* ... */)).block()!!
```
