package com.ord.core.user.api.requests

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@Schema(description = "Time zone used to cut days for streaks and goals")
data class UpdateTimezoneRequest(
    @field:NotBlank(message = "Timezone is required")
    @field:Size(max = 64, message = "Timezone must be at most 64 characters")
    @Schema(description = "IANA time zone id", example = "Europe/Warsaw")
    val timezone: String,
)
