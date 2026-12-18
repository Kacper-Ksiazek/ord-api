package com.ord.features.progress.service

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.user.model.UserDTO
import com.ord.features.game.model.finished_game.FinishedGameEntity
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import reactor.core.publisher.Mono
import java.util.*

interface ProgressService {
    fun recordWordAdded(
        wordId: UUID,
        userId: UUID,
        language: LanguageName,
        sourceWord: String,
    ): Mono<Void>

    fun recordWordMastered(
        wordId: UUID,
        userId: UUID,
        language: LanguageName,
        sourceWord: String,
        reviews: Int,
        days: Long,
    ): Mono<Void>

    fun recordGameCompleted(game: FinishedGameEntity): Mono<Void>

    fun getOverview(user: UserDTO): Mono<ProgressOverviewResponse>

    fun getEvents(user: UserDTO, page: Int, perPage: Int): Mono<PaginatedDataResponse<ActivityEventResponse>>
}
