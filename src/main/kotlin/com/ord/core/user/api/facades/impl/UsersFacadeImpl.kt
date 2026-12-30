package com.ord.core.user.api.facades.impl

import com.ord.core.langugae_proficiency.model.LanguageProficiencyEntity
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import com.ord.core.security.UserRepository
import com.ord.core.user.api.facades.UsersFacade
import com.ord.core.user.api.requests.InitUserAccountRequest
import com.ord.core.user.api.requests.UpdateSelectedLearningLanguageRequest
import com.ord.core.user.api.requests.UpdateTimezoneRequest
import com.ord.core.user.api.responses.MeResponse
import com.ord.core.user.model.UserDTO
import com.ord.exceptions.REST.BadRequestException
import com.ord.exceptions.REST.NotFoundException
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.ZoneId
import java.util.UUID

@Component
class UsersFacadeImpl(
    private val languageProficiencyService: LanguageProficiencyService,
    private val userRepository: UserRepository,
) : UsersFacade {
    override fun me(
        user: UserDTO,
    ): Mono<ResponseEntity<MeResponse>> {
        return languageProficiencyService
            .findAll(user.id)
            .collectMap({ it.language }, { it.level })
            .map { languages ->
                MeResponse(
                    name = user.name,
                    email = user.email,
                    nativeLanguage = user.nativeLanguage,
                    isAccountInitialized = user.isAccountInitialized,
                    timezone = user.timezone,
                    selectedLearningLanguage = user.selectedLearningLanguage
                )
            }
            .map { ResponseEntity.ok(it) }
    }

    override fun updateTimezone(
        userId: UUID,
        body: UpdateTimezoneRequest,
    ): Mono<ResponseEntity<MeResponse>> {
        // Only region ids (e.g. Europe/Warsaw): offsets like "UTC+2" mean different things in Java and in Postgres.
        if (body.timezone !in ZoneId.getAvailableZoneIds()) {
            return Mono.error(BadRequestException("Unknown time zone: ${body.timezone}"))
        }
        val timezone = body.timezone

        return userRepository
            .findById(userId)
            .switchIfEmpty(Mono.error(NotFoundException("User not found")))
            .flatMap { user ->
                user.timezone = timezone
                userRepository.save(user)
            }
            .map { user ->
                MeResponse(
                    name = user.name,
                    email = user.email,
                    nativeLanguage = user.nativeLanguage,
                    isAccountInitialized = user.isAccountInitialized,
                    timezone = user.timezone,
                    selectedLearningLanguage = user.selectedLearningLanguage
                )
            }
            .map { ResponseEntity.ok(it) }
    }

    override fun updateSelectedLearningLanguage(
        userId: UUID,
        body: UpdateSelectedLearningLanguageRequest,
    ): Mono<ResponseEntity<MeResponse>> {
        val language = body.selectedLearningLanguage

        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId, language)
            .then(
                userRepository
                    .findById(userId)
                    .switchIfEmpty(Mono.error(NotFoundException("User not found")))
            )
            .flatMap { user ->
                user.selectedLearningLanguage = language
                userRepository.save(user)
            }
            .map { user ->
                MeResponse(
                    name = user.name,
                    email = user.email,
                    nativeLanguage = user.nativeLanguage,
                    isAccountInitialized = user.isAccountInitialized,
                    timezone = user.timezone,
                    selectedLearningLanguage = user.selectedLearningLanguage
                )
            }
            .map { ResponseEntity.ok(it) }
    }

    override fun initUserAccount(
        userId: UUID,
        body: InitUserAccountRequest
    ): Mono<ResponseEntity<MeResponse>> {
        return userRepository
            .findById(userId)
            .switchIfEmpty(Mono.error(NotFoundException("User not found")))
            .flatMap { user ->
                user.name = body.name
                user.nativeLanguage = body.nativeLanguage
                user.selectedLearningLanguage = body.selectedLearningLanguage
                user.isAccountInitialized = true

                userRepository.save(user)
            }
            .flatMap { savedUser ->
                Flux.fromIterable(body.languageProficiencies)
                    .flatMap { proficiency ->
                        languageProficiencyService.save(
                            LanguageProficiencyEntity(
                                userId = savedUser.id!!,
                                language = proficiency.language,
                                level = proficiency.level,
                                translateTo = proficiency.translateTo,
                                generativeContentLanguage = proficiency.generativeContentLanguage
                            )
                        )
                    }
                    .then(Mono.just(savedUser))
            }
            .map { user ->
                MeResponse(
                    name = user.name,
                    email = user.email,
                    nativeLanguage = user.nativeLanguage,
                    isAccountInitialized = user.isAccountInitialized,
                    timezone = user.timezone,
                    selectedLearningLanguage = user.selectedLearningLanguage
                )
            }
            .map { ResponseEntity.ok(it) }
    }
}