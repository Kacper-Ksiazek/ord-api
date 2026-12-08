package com.ord.e2e

/** Shared JUnit resource-lock keys for e2e tests that touch the same seeded rows. */
object E2eTestResourceLocks {
    /** The four Flyway-seeded e2e worker users (`e2e-ci-w0..3@ord.test`) and their proficiencies. */
    const val WORKER_USERS = "e2e-worker-users"
}
