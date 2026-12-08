package com.ord

import com.ord.core.ai_provider.OpenAIRetryPolicyTest
import com.ord.core.auth.email.OtpEmailCopyCatalogTest
import com.ord.openapi.TestOpenApiSpec
import com.ord.features.conversation.models.conversation.RecencyBucketCalculatorTest
import com.ord.features.conversation.models.conversation_activity.ConversationActivityCalculatorTest
import com.ord.features.home.model.HomeMapperTest
import org.junit.platform.suite.api.SelectClasses
import org.junit.platform.suite.api.SelectPackages
import org.junit.platform.suite.api.Suite
import org.junit.platform.suite.api.SuiteDisplayName


/**
 * Selects test classes directly (packages + classes) instead of nesting the feature suites:
 * every nested `@Suite` runs as its own launch, one after another, which would cap class-level
 * parallelism (`junit-platform.properties`) to the classes of a single sub-suite.
 */
@Suite
@SuiteDisplayName("ORD API - All Tests")
@SelectPackages(
    "com.ord.controllers",
    "com.ord.e2e",
)
@SelectClasses(
    value = [
        OtpEmailCopyCatalogTest::class,
        TestOpenApiSpec::class,
        RecencyBucketCalculatorTest::class,
        ConversationActivityCalculatorTest::class,
        HomeMapperTest::class,
        OpenAIRetryPolicyTest::class,
    ]
)
class AllTestsSuite
