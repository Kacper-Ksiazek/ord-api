package com.ord.features.game.model.ongoing_game
import com.ord.shared.utils.OrdJsonMapper

import com.ord.core.user.model.UserMapper
import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.features.game.model.ongoing_game.json.ConversationRoundProperAnswers
import com.ord.features.game.model.ongoing_game.json.CrosswordProperAnswers
import com.ord.features.game.model.ongoing_game.json.WordsTypingProperAnswers
import tools.jackson.core.type.TypeReference
import com.ord.features.game.model.ongoing_game.json.SentencesWritingProperAnswers
import io.r2dbc.postgresql.codec.Json
import org.springframework.stereotype.Component

fun OngoingGameEntity.toSentencesWritingDTO(ongoingGameMapper: OngoingGameMapper): OngoingSentencesWritingGameDTO {
    if (this.type != GameType.SENTENCES_WRITING) {
        throw IllegalArgumentException("Entity type is not SENTENCES_WRITING")
    }

    return ongoingGameMapper.toSentencesWritingDTO(this)
}

@Component
class OngoingGameMapper(
    private val userMapper: UserMapper,
) {
    val jsonObjectMapper = OrdJsonMapper.instance

    fun toCrosswordDTO(entity: OngoingGameEntity): OngoingCrosswordGameDTO {
        return entity.convertToCertainDTO(object : TypeReference<CrosswordProperAnswers>() {})
    }

    fun toWordsTypingDTO(entity: OngoingGameEntity): OngoingWordsTypingGameDTO {
        return entity.convertToCertainDTO(object : TypeReference<WordsTypingProperAnswers>() {})
    }

    fun toSentencesWritingDTO(entity: OngoingGameEntity): OngoingSentencesWritingGameDTO {
        return entity.convertToCertainDTO(object : TypeReference<SentencesWritingProperAnswers>() {})
    }

    fun toConversationRoundDTO(entity: OngoingGameEntity): OngoingConversationRoundGameDTO {
        return entity.convertToCertainDTO(object : TypeReference<ConversationRoundProperAnswers>() {})
    }

    fun toDTO(entity: OngoingGameEntity): OngoingGameDTO<*> {
        return when (entity.type) {
            GameType.CROSSWORD -> toCrosswordDTO(entity)
            GameType.WORDS_TYPING -> toWordsTypingDTO(entity)
            GameType.SENTENCES_WRITING -> toSentencesWritingDTO(entity)
            GameType.CONVERSATION_ROUND -> toConversationRoundDTO(entity)
        }
    }

    fun toEntity(dto: OngoingGameDTO<*>): OngoingGameEntity {
        return OngoingGameEntity(
            id = dto.id,

            type = dto.type,
            language = dto.language,
            difficulty = dto.difficulty,
            properAnswers = serializeProperAnswers(dto.properAnswers),

            userId = dto.userId,
            createdAt = dto.createdAt
        )
    }


    fun <T> serializeProperAnswers(properAnswers: T): Json {
        return Json.of(jsonObjectMapper.writeValueAsString(properAnswers))
    }

    private fun <T : Any> OngoingGameEntity.convertToCertainDTO(typeReference: TypeReference<T>): OngoingGameDTO<T> {
        return OngoingGameDTO(
            id = id ?: error("OngoingGame id must not be null"),
            properAnswers = jsonObjectMapper.readValue(properAnswers.asString(), typeReference),
            type = type,
            language = language,
            difficulty = difficulty,
            userId = userId,
            createdAt = createdAt
        )
    }
}

