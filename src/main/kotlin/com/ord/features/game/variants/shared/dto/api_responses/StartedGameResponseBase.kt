package com.ord.features.game.variants.shared.dto.api_responses

import java.util.*

interface StartedGameResponseBase<GameInstruction> {
    val gameId: UUID
    val instruction: GameInstruction
}
