package com.ord.features.game.api.controllers

import com.ord.config.OpenApiSecurity
import com.ord.core.auth.annotations.AuthenticatedUser
import com.ord.core.user.model.UserDTO
import com.ord.features.game.variants.conversation_round.api.ConversationRoundGameFacade
import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.CheckedConversationRoundAnswerResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.StartedConversationRoundResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

@RestController
@RequestMapping("/api/v1/games/conversation-round")
@Tag(
    name = "3. Games: Conversation Round",
    description = "Short practice round built from one conversation"
)
@SecurityRequirement(name = OpenApiSecurity.AUTH_COOKIE)
class ConversationRoundGameController(
    private val conversationRoundGameFacade: ConversationRoundGameFacade
) {
    @PostMapping("/start")
    @Operation(
        summary = "Start a conversation round",
        description = "Build 3 to 5 short cards from the mistakes, phrases and sentences of one conversation. Missed cards come first and completed ones are left out"
    )
    @ApiResponses(value = [
        ApiResponse(
            responseCode = "200",
            description = "Round started successfully"
        ),
        ApiResponse(
            responseCode = "400",
            description = "Invalid request data, or fewer than 3 cards can be made",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "404",
            description = "Conversation not found",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "502",
            description = "The AI cards failed and there are fewer than 3 cards without them. The same request can be sent again",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = [Content()]
        )
    ])
    fun startConversationRound(
        @Parameter(hidden = true) @AuthenticatedUser user: UserDTO,
        @Valid @RequestBody body: StartConversationRoundRequest
    ): Mono<ResponseEntity<StartedConversationRoundResponse>> = conversationRoundGameFacade.startGame(user.id, body)

    @PostMapping("/check-answer")
    @Operation(
        summary = "Check the answer to one card",
        description = "There is one try per card: the first result is final and a repeated call returns it. A blank answer shows the correct one and counts as incorrect"
    )
    @ApiResponses(value = [
        ApiResponse(
            responseCode = "200",
            description = "Answer checked successfully"
        ),
        ApiResponse(
            responseCode = "400",
            description = "Invalid request data",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "404",
            description = "Game or card not found",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "502",
            description = "The AI review failed. Nothing is stored, so the same answer can be sent again",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = [Content()]
        )
    ])
    fun checkConversationRoundAnswer(
        @Parameter(hidden = true) @AuthenticatedUser user: UserDTO,
        @Valid @RequestBody body: CheckConversationRoundAnswerRequest
    ): Mono<ResponseEntity<CheckedConversationRoundAnswerResponse>> = conversationRoundGameFacade.checkAnswer(user.id, body)

    @PostMapping("/finish")
    @Operation(
        summary = "Finish a conversation round",
        description = "Complete the round and receive the final score. Cards without a checked answer count as incorrect"
    )
    @ApiResponses(value = [
        ApiResponse(
            responseCode = "200",
            description = "Round finished successfully"
        ),
        ApiResponse(
            responseCode = "400",
            description = "Invalid request data",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "404",
            description = "Game not found",
            content = [Content()]
        ),
        ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = [Content()]
        )
    ])
    fun finishConversationRound(
        @Parameter(hidden = true) @AuthenticatedUser user: UserDTO,
        @Valid @RequestBody body: FinishConversationRoundRequest
    ): Mono<ResponseEntity<FinishedConversationRoundResponse>> = conversationRoundGameFacade.finishGame(user.id, body)
}
