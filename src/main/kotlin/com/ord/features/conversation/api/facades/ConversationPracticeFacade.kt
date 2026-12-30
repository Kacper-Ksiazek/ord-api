package com.ord.features.conversation.api.facades

import com.ord.features.conversation.api.facades.helpers.ai_responses.ReviewedPracticeAnswer
import com.ord.features.conversation.api.facades.helpers.ai_responses.SuggestedConversationReplies
import com.ord.features.conversation.api.facades.helpers.ai_responses.UsedPhrases
import com.ord.features.conversation.api.requests.FindUsedPhrasesRequest
import com.ord.features.conversation.api.requests.ReviewPracticeAnswerRequest
import com.ord.features.conversation.api.requests.SuggestConversationRepliesRequest
import org.springframework.http.ResponseEntity
import reactor.core.publisher.Mono
import java.util.UUID

/**
 * On-demand help for the learner during a conversation. Nothing here is persisted.
 */
interface ConversationPracticeFacade {
    /**
     * Suggests a few different ways for the learner to continue the conversation.
     */
    fun suggestReplies(
        userId: UUID,
        body: SuggestConversationRepliesRequest
    ): Mono<ResponseEntity<SuggestedConversationReplies>>

    /**
     * Reviews the learner's own correction of a mistake, accepting any version that is correct.
     */
    fun reviewPracticeAnswer(
        userId: UUID,
        body: ReviewPracticeAnswerRequest
    ): Mono<ResponseEntity<ReviewedPracticeAnswer>>

    /**
     * Finds which suggested phrases the learner used in a message, in any grammatical form.
     */
    fun findUsedPhrases(
        userId: UUID,
        body: FindUsedPhrasesRequest
    ): Mono<ResponseEntity<UsedPhrases>>
}
