package com.ord.features.game.variants.words_typing.dto.api_responses

import com.ord.features.game.variants.shared.dto.api_responses.StartedGameResponseBase
import com.ord.features.game.variants.words_typing.dto.WordsTypingInstruction
import java.util.*

data class StartedWordsTypingGameResponse(
    override val gameId: UUID,
    override val instruction: WordsTypingInstruction,
) : StartedGameResponseBase<WordsTypingInstruction>
