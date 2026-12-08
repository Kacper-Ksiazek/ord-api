package com.ord.controllers.bases

import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.AfterAllCallback
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/**
 * Deletes the users a [ControllerTestBase] created (and, through `ON DELETE CASCADE`, their data)
 * once the test instance that owns them is done:
 *
 * - `PER_METHOD` classes (the default): after every test, so each test starts from a clean slate.
 * - `PER_CLASS` classes (e.g. nested classes that set up users in `@BeforeAll` or field initializers):
 *   after the whole class, because their users are shared by all of its tests.
 *
 * Runs after the test's own `@AfterEach` / `@AfterAll` methods, so those can still use the users.
 * Only the users this instance created are deleted, which keeps classes running in parallel isolated.
 */
class DeleteCreatedUsersExtension : AfterEachCallback, AfterAllCallback {

    override fun afterEach(context: ExtensionContext) {
        if (context.testInstanceLifecycle.orElse(TestInstance.Lifecycle.PER_METHOD) == TestInstance.Lifecycle.PER_METHOD) {
            deleteUsersCreatedBy(context)
        }
    }

    override fun afterAll(context: ExtensionContext) {
        // Test instances are only available here for PER_CLASS classes.
        deleteUsersCreatedBy(context)
    }

    private fun deleteUsersCreatedBy(context: ExtensionContext) {
        context.testInstances.ifPresent { instances ->
            instances.allInstances
                .filterIsInstance<ControllerTestBase>()
                .forEach { it.deleteCreatedUsers() }
        }
    }
}
