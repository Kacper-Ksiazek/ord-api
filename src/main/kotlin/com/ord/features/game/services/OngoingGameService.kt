package com.ord.features.game.services

import com.ord.features.game.model.finished_game.FinishedGameEntity
import com.ord.features.game.model.ongoing_game.OngoingGameDTO
import com.ord.features.game.model.ongoing_game.OngoingGameEntity
import com.ord.shared.services.UserResourceService
import reactor.core.publisher.Mono
import java.util.*

interface OngoingGameService : UserResourceService<OngoingGameEntity> {
    /**
     * Takes the game away from concurrent requests and runs [work] in the same transaction.
     * Only the request that wins the claim runs [work]; the others fail with 404 and change nothing.
     * Review, mastery updates, the finished game and its XP therefore commit or roll back together.
     */
    fun <T : Any> claimAndRun(
        ongoingGame: OngoingGameDTO<*>,
        work: () -> Mono<T>
    ): Mono<T>

    /**
     * Locks the game and gives [work] its current state in one transaction, so concurrent changes of the same
     * game wait for each other. Fails with 404 when the game is gone. Never call an external service in [work].
     */
    fun <T : Any> lockAndRun(
        ongoingGameId: UUID,
        userId: UUID,
        work: (OngoingGameEntity) -> Mono<T>
    ): Mono<T>

    fun completeGame(
        ongoingGame: OngoingGameDTO<*>,
        score: Int,
        duration: String
    ): Mono<Void>

    fun cancelGame(
        ongoingGameId: UUID,
        userId: UUID,
        duration: String
    ): Mono<Void>
}