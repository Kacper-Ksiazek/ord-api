package com.ord.features.progress.api.facades.impl

import com.ord.core.user.model.UserDTO
import com.ord.features.progress.api.facades.ProgressFacade
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import com.ord.features.progress.service.ProgressService
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono

@Service
class ProgressFacadeImpl(
    private val progressService: ProgressService,
) : ProgressFacade {
    override fun getOverview(user: UserDTO): Mono<ResponseEntity<ProgressOverviewResponse>> {
        return progressService.getOverview(user).map { ResponseEntity.ok(it) }
    }

    override fun getEvents(
        user: UserDTO,
        page: Int?,
        perPage: Int?,
    ): Mono<ResponseEntity<PaginatedDataResponse<ActivityEventResponse>>> {
        return progressService
            .getEvents(
                user = user,
                page = maxOf(page ?: 0, 0),
                perPage = (perPage ?: DEFAULT_PER_PAGE).coerceIn(1, MAX_PER_PAGE),
            )
            .map { ResponseEntity.ok(it) }
    }

    private companion object {
        const val DEFAULT_PER_PAGE = 20
        const val MAX_PER_PAGE = 100
    }
}
