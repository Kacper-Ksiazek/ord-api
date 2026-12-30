package com.ord.core.user.api.requests

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotNull

@Schema(description = "Language the user is currently learning; drives vocabulary, progress, and AI features")
data class UpdateSelectedLearningLanguageRequest(
    @field:NotNull(message = "Learning language is required")
    @Schema(description = "Supported learning language", example = "POLISH")
    val selectedLearningLanguage: LanguageName,
)