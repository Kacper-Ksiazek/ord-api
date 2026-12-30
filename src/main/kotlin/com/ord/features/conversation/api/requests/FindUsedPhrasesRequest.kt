package com.ord.features.conversation.api.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

/**
 * Asks which of the suggested [phrases] the learner used in [message], in any grammatical form.
 */
data class FindUsedPhrasesRequest(
    val conversationId: UUID,

    @field:NotBlank(message = "Message cannot be blank")
    @field:Size(max = 5000, message = "Message must be at most 5000 characters")
    val message: String,

    @field:NotEmpty(message = "Phrases cannot be empty")
    @field:Size(max = 100, message = "At most 100 phrases are allowed")
    val phrases: List<String>
)
