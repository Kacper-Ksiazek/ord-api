package com.ord.features.game.repositories

import com.ord.features.game.model.ongoing_game.OngoingGameEntity
import com.ord.shared.repositories.UserResourceRepository
import org.springframework.data.r2dbc.repository.Modifying
import org.springframework.data.r2dbc.repository.Query
import reactor.core.publisher.Mono
import java.util.*

interface OngoingGameRepository : UserResourceRepository<OngoingGameEntity> {
    /**
     * Atomically takes the game away from concurrent requests.
     * @return the number of deleted rows: 1 for the request that won, 0 for every other one.
     */
    @Modifying
    @Query("DELETE FROM ongoing_games WHERE id = :id AND user_id = :userId")
    fun claimById(id: UUID, userId: UUID): Mono<Long>

    /** Locks the game until the surrounding transaction ends. */
    @Query("SELECT * FROM ongoing_games WHERE id = :id AND user_id = :userId FOR UPDATE")
    fun findByIdForUpdate(id: UUID, userId: UUID): Mono<OngoingGameEntity>
}
