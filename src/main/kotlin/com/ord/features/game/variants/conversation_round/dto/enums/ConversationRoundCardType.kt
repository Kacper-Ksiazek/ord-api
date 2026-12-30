package com.ord.features.game.variants.conversation_round.dto.enums

import com.ord.shared.annotations.ExportToOpenAPI

@ExportToOpenAPI
enum class ConversationRoundCardType {
    /** Correct a fragment of the learner's own sentence. */
    FIX_MISTAKE,

    /** Type the phrase missing from a sentence. */
    FILL_GAP,

    /** Rewrite a correct but plain sentence of the learner. */
    SAY_IT_BETTER,

    /** Write one new sentence that uses a rule the learner broke before. */
    SAME_RULE
}
