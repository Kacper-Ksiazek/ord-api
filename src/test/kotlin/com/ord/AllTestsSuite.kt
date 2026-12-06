package com.ord

import com.ord.controllers.AllControllersTestsSuite
import com.ord.core.ai_provider.OpenAIRetryPolicyTest
import com.ord.core.auth.email.OtpEmailCopyCatalogTest
import com.ord.e2e.TestE2eUserProvisioner
import com.ord.openapi.TestOpenApiSpec
import com.ord.e2e.TestE2eWhitelistGuard
import com.ord.e2e.TestE2eWorkerFlywaySeed
import com.ord.features.conversation.models.conversation.RecencyBucketCalculatorTest
import com.ord.features.conversation.models.conversation_activity.ConversationActivityCalculatorTest
import com.ord.features.home.model.HomeMapperTest
import org.junit.platform.suite.api.SelectClasses
import org.junit.platform.suite.api.Suite
import org.junit.platform.suite.api.SuiteDisplayName


@Suite
@SuiteDisplayName("ORD API - All Tests")
@SelectClasses(
    value = [
        AllControllersTestsSuite::class,
        OtpEmailCopyCatalogTest::class,
        TestOpenApiSpec::class,
        RecencyBucketCalculatorTest::class,
        ConversationActivityCalculatorTest::class,
        HomeMapperTest::class,
        OpenAIRetryPolicyTest::class,
        TestE2eWorkerFlywaySeed::class,
        TestE2eUserProvisioner::class,
        TestE2eWhitelistGuard::class,
    ]
)
class AllTestsSuite