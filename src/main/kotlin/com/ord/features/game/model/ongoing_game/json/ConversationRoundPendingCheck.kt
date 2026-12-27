package com.ord.features.game.model.ongoing_game.json

import java.time.Instant
import java.util.UUID

data class ConversationRoundPendingCheck(
    val token: UUID,
    val expiresAt: Instant
)
