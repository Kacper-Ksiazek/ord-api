package com.ord.testing_utils.api.clients

import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import com.ord.testing_utils.api.APITestClient
import com.ord.testing_utils.api.dto.APIClientResponse
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import org.springframework.core.ParameterizedTypeReference
import org.springframework.test.web.reactive.server.WebTestClient

class ProgressAPIClient(
    webClient: WebTestClient,
) : APITestClient(webClient) {
    val baseUrl = "/api/v1/progress"

    fun getOverview(
        user: MockedAuthenticatedUser? = null,
    ): APIClientResponse<ProgressOverviewResponse?> {
        return get(
            url = "$baseUrl/overview",
            user = user,
            responseBodyType = object : ParameterizedTypeReference<ProgressOverviewResponse>() {},
        )
    }

    fun getEvents(
        user: MockedAuthenticatedUser? = null,
        page: Int? = null,
        perPage: Int? = null,
    ): APIClientResponse<PaginatedDataResponse<ActivityEventResponse>?> {
        val queryParams = mutableMapOf<String, String>()
        page?.let { queryParams["page"] = it.toString() }
        perPage?.let { queryParams["perPage"] = it.toString() }

        return get(
            url = "$baseUrl/events",
            queryParams = queryParams,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<PaginatedDataResponse<ActivityEventResponse>>() {},
        )
    }
}
