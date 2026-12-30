package com.ord.features.conversation.api.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

/**
 * The learner's attempt at fixing a mistake from one of their own messages.
 *
 * @property sentence The learner's sentence with [phrase] still wrong
 * @property phrase The incorrect fragment
 * @property correctForm The correction suggested when the message was analysed
 * @property answer What the learner wrote instead of [phrase]
 */
data class ReviewPracticeAnswerRequest(
    val conversationId: UUID,

    @field:NotBlank(message = "Sentence cannot be blank")
    @field:Size(max = 2000, message = "Sentence must be at most 2000 characters")
    val sentence: String,

    @field:NotBlank(message = "Phrase cannot be blank")
    @field:Size(max = 1000, message = "Phrase must be at most 1000 characters")
    val phrase: String,

    @field:NotBlank(message = "Correct form cannot be blank")
    @field:Size(max = 1000, message = "Correct form must be at most 1000 characters")
    val correctForm: String,

    @field:NotBlank(message = "Answer cannot be blank")
    @field:Size(max = 1000, message = "Answer must be at most 1000 characters")
    val answer: String
)
