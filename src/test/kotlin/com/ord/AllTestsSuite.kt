package com.ord

import com.ord.core.ai_provider.OpenAIRetryPolicyTest
import com.ord.core.auth.email.OtpEmailCopyCatalogTest
import com.ord.core.word.api.ai.WordFillGapsPromptFormatterTest
import com.ord.exceptions.RESTExceptionHandlerTest
import com.ord.features.ai_explainer.ExplainPhraseKindTest
import com.ord.openapi.TestOpenApiSpec
import com.ord.security.TestSecurityRouteAccess
import com.ord.shared.prompts.PromptTest
import com.ord.stubs.ai.AIPromptParsingUtilsTest
import com.ord.utils.TestEnumUtils
import com.ord.utils.TestStringUtils
import com.ord.features.conversation.models.conversation.RecencyBucketCalculatorTest
import com.ord.features.conversation.services.AIInterlocutorAvatarSelectorTest
import com.ord.features.conversation.services.AIInterlocutorNameValidatorTest
import com.ord.features.conversation.services.SequentialInterlocutorAvatarSelectionTest
import com.ord.features.conversation.services.InterlocutorRegenerateAvatarSelectionTest
import com.ord.features.conversation.services.InterlocutorSevenCallProductionSequenceTest
import com.ord.features.conversation.services.InterlocutorStrictVsOrderingSelectionTest
import com.ord.features.conversation.services.AIInterlocutorGenerationSessionStoreTest
import com.ord.audit.ProductionAuditEvidenceTest
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisSanitizerTest
import com.ord.features.conversation.models.ai_message_tips.LearningTipNativeLanguageEquivalentSanitizerTest
import com.ord.features.conversation.models.conversation_activity.ConversationActivityCalculatorTest
import com.ord.features.game.crossword.CrosswordInstructionTest
import com.ord.features.game.variants.conversation_round.cards.ConversationRoundPlanTest
import com.ord.features.progress.model.LevelProgressTest
import com.ord.features.progress.model.StreakSummaryTest
import com.ord.core.word.models.word_progress.ApplyReviewTest
import com.ord.features.game.variants.sentences_writing.SentencesWritingReviewEvaluationTest
import com.ord.features.game.variants.sentences_writing.SentencesWritingReviewLegacyBehaviorTest
import com.ord.features.game.variants.shared.dto.IdentifiableReviewedWordAnswerDisplayPointsTest
import com.ord.features.game.variants.shared.enums.WordAnswerScoreTest
import com.ord.features.progress.model.GameXpTest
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
    "com.ord.architecture",
    "com.ord.controllers",
    "com.ord.e2e",
)
@SelectClasses(
    value = [
        OtpEmailCopyCatalogTest::class,
        TestOpenApiSpec::class,
        TestSecurityRouteAccess::class,
        RESTExceptionHandlerTest::class,
        RecencyBucketCalculatorTest::class,
        AIInterlocutorAvatarSelectorTest::class,
        AIInterlocutorNameValidatorTest::class,
        SequentialInterlocutorAvatarSelectionTest::class,
        InterlocutorRegenerateAvatarSelectionTest::class,
        InterlocutorSevenCallProductionSequenceTest::class,
        InterlocutorStrictVsOrderingSelectionTest::class,
        AIInterlocutorGenerationSessionStoreTest::class,
        ConversationUserMessageAnalysisSanitizerTest::class,
        ProductionAuditEvidenceTest::class,
        ConversationActivityCalculatorTest::class,
        LearningTipNativeLanguageEquivalentSanitizerTest::class,
        ApplyReviewTest::class,
        ConversationRoundPlanTest::class,
        WordAnswerScoreTest::class,
        IdentifiableReviewedWordAnswerDisplayPointsTest::class,
        GameXpTest::class,
        LevelProgressTest::class,
        CrosswordInstructionTest::class,
        SentencesWritingReviewEvaluationTest::class,
        SentencesWritingReviewLegacyBehaviorTest::class,
        StreakSummaryTest::class,
        OpenAIRetryPolicyTest::class,
        WordFillGapsPromptFormatterTest::class,
        ExplainPhraseKindTest::class,
        AIPromptParsingUtilsTest::class,
        PromptTest::class,
        TestEnumUtils::class,
        TestStringUtils::class,
    ]
)
class AllTestsSuite
