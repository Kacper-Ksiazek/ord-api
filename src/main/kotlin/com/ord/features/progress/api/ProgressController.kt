package com.ord.features.progress.api

import com.ord.config.OpenApiSecurity
import com.ord.core.auth.annotations.AuthenticatedUser
import com.ord.core.user.model.UserDTO
import com.ord.features.progress.api.facades.ProgressFacade
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/progress")
@Tag(
    name = "6. Progress",
    description = "XP, streak, word mastery, daily and weekly goals, and the activity feed",
)
@SecurityRequirement(name = OpenApiSecurity.AUTH_COOKIE)
class ProgressController(
    private val progressFacade: ProgressFacade,
) {
    @GetMapping("/overview")
    @Operation(
        summary = "Get progress overview",
        description = "XP and level, streak, word mastery distribution and current daily/weekly goals for the user's selected learning language. Days are cut in the user's time zone. When no language is selected, everything is zero.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "Progress overview retrieved successfully",
                content = [Content(mediaType = "application/json", schema = Schema(implementation = ProgressOverviewResponse::class))],
            ),
            ApiResponse(responseCode = "401", description = "Unauthorized", content = [Content()]),
        ],
    )
    fun getProgressOverview(
        @Parameter(hidden = true) @AuthenticatedUser user: UserDTO,
    ) = progressFacade.getOverview(user)

    @GetMapping("/events")
    @Operation(
        summary = "Get activity feed",
        description = "Paginated feed of XP events (completed games, mastered words, unlocked goals, added words), newest first, for the user's selected learning language. Words added on the same day are grouped into one item. `perPage` is capped at 100.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "Activity feed retrieved successfully"),
            ApiResponse(responseCode = "401", description = "Unauthorized", content = [Content()]),
        ],
    )
    fun getProgressEvents(
        @Parameter(hidden = true) @AuthenticatedUser user: UserDTO,
        @RequestParam(required = false) page: Int?,
        @RequestParam(required = false) perPage: Int?,
    ) = progressFacade.getEvents(user = user, page = page, perPage = perPage)
}
