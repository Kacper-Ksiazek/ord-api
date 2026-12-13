package com.ord.seeders.factories

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word.WordEntity
import com.ord.core.word.models.word.enums.WordExtraMark
import com.ord.core.word.models.word.enums.WordType
import com.ord.seeders.factories.bases.FactoryBase
import com.ord.shared.utils.EnumUtils.getRandomValue
import com.ord.shared.utils.EnumUtils.getRandomValueOrNull
import org.springframework.stereotype.Component
import java.util.*

@Component
class WordFactory : FactoryBase() {
    /**
     * [userId] is required on purpose: the factory used to create a brand-new user when it was omitted, and that
     * user was never registered for cleanup (so it leaked from the shared test DB). Pass the acting user, or a
     * tracked "other" user (see `WordCRUDTestBase.seedWordOfOtherUser`).
     */
    fun mockEntity(
        sourceWord: String = UUID.randomUUID().toString(),
        translation: String = faker.name().title(),
        definition: String = faker.name().title(),
        isBookmarked: Boolean = faker.bool().bool(),
        type: WordType = WordType::class.getRandomValue(),
        extraMark: WordExtraMark? = WordExtraMark::class.getRandomValueOrNull(changesForNull = 75),
        language: LanguageName = LanguageName::class.getRandomValue(),
        userId: UUID,
        bankId: UUID? = null,
        bankGroupId: UUID? = null,
    ): WordEntity {
        return WordEntity(
            sourceWord = sourceWord,
            translation = translation,
            definition = definition,
            isBookmarked = isBookmarked,
            type = type,
            extraMark = extraMark,
            language = language,
            userId = userId,
            bankId = bankId,
            bankGroupId = bankGroupId,
        )
    }
}
