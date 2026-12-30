package com.ord.features.game.services.impl

import com.ord.exceptions.REST.NotFoundException
import com.ord.features.game.model.ongoing_game.OngoingGameDTO
import com.ord.features.game.model.ongoing_game.OngoingGameEntity
import com.ord.features.game.model.ongoing_game.OngoingGameMapper
import com.ord.features.game.model.ongoing_game.extensions.cancel
import com.ord.features.game.model.ongoing_game.extensions.finish
import com.ord.features.game.repositories.OngoingGameRepository
import com.ord.features.game.services.FinishedGameService
import com.ord.features.game.services.OngoingGameService
import com.ord.features.progress.service.ProgressService
import com.ord.shared.repositories.UserResourceRepository
import org.springframework.data.repository.reactive.ReactiveCrudRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.reactive.TransactionalOperator
import reactor.core.publisher.Mono
import java.util.*

@Service
class OngoingGameServiceImpl(
    val ongoingGameRepository: OngoingGameRepository,
    val progressService: ProgressService,
    val ongoingGameMapper: OngoingGameMapper,
    val finishedGameService: FinishedGameService,
    val transactionalOperator: TransactionalOperator
) : OngoingGameService {
    override val repository: OngoingGameRepository = ongoingGameRepository

    override fun <T : Any> claimAndRun(
        ongoingGame: OngoingGameDTO<*>,
        work: () -> Mono<T>
    ): Mono<T> {
        return claim(ongoingGame.id, ongoingGame.userId)
            .then(Mono.defer(work))
            .`as`(transactionalOperator::transactional)
    }

    override fun <T : Any> lockAndRun(
        ongoingGameId: UUID,
        userId: UUID,
        work: (OngoingGameEntity) -> Mono<T>
    ): Mono<T> {
        return repository.findByIdForUpdate(ongoingGameId, userId)
            .switchIfEmpty(Mono.error(NotFoundException("Ongoing game $ongoingGameId not found")))
            .flatMap(work)
            .`as`(transactionalOperator::transactional)
    }

    /** Must run inside [claimAndRun]: it does not remove the ongoing game itself. */
    override fun completeGame(
        ongoingGame: OngoingGameDTO<*>,
        score: Int,
        duration: String
    ): Mono<Void> {
        return finishedGameService
            .save(ongoingGame.finish(score, duration))
            .flatMap { finishedGame -> progressService.recordGameCompleted(finishedGame) }
            .`as`(transactionalOperator::transactional)
            .then()
    }

    override fun cancelGame(
        ongoingGameId: UUID,
        userId: UUID,
        duration: String
    ): Mono<Void> {
        return findByIdOrFail(id = ongoingGameId, userId = userId)
            .map { ongoingGameMapper.toDTO(it) }
            .flatMap { ongoingGame ->
                claim(ongoingGameId, userId)
                    .then(finishedGameService.save(ongoingGame.cancel(duration)))
            }
            .`as`(transactionalOperator::transactional)
            .then()
    }

    private fun claim(ongoingGameId: UUID, userId: UUID): Mono<Void> {
        return repository.claimById(ongoingGameId, userId)
            .filter { deleted -> deleted > 0 }
            .switchIfEmpty(Mono.error(NotFoundException("Ongoing game $ongoingGameId not found")))
            .then()
    }
}
