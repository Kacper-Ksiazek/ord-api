package com.ord.features.progress.api.facades

import com.ord.core.user.model.UserDTO
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import org.springframework.http.ResponseEntity
import reactor.core.publisher.Mono

interface ProgressFacade {
    fun getOverview(user: UserDTO): Mono<ResponseEntity<ProgressOverviewResponse>>

    fun getEvents(
        user: UserDTO,
        page: Int?,
        perPage: Int?,
    ): Mono<ResponseEntity<PaginatedDataResponse<ActivityEventResponse>>>
}
