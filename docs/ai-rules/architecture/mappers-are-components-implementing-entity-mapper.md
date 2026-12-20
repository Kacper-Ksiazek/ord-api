# Mappers are `@Component`s implementing the entity-mapper interfaces

Entity↔DTO conversion lives in dedicated mapper classes annotated `@Component`, implementing `UnidirectionalEntityMapper<Entity, DTO>` (override `toDTO`) — or `BidirectionalEntityMapper<Entity, DTO>` when `toEntity` is also needed. Mappers live beside the model they map (in its `model/` or `models/` package) and are injected into facades/repositories; never inline ad-hoc DTO construction where a mapper exists.

## Good

```kotlin
@Component
class ConversationMapper(
    private val userMapper: UserMapper,
    private val conversationMessageMapper: ConversationMessageMapper,
) : UnidirectionalEntityMapper<ConversationEntity, ConversationDTO> {
    override fun toDTO(entity: ConversationEntity): ConversationDTO {
        return ConversationDTO(
            id = entity.id ?: error("Conversation id must not be null"),
            topic = entity.topic,
            language = entity.language,
            messages = entity.messages.map { conversationMessageMapper.toDTO(it) }.toMutableList(),
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
        )
    }
}
```

## Bad

```kotlin
// Plain object, no @Component, not implementing the mapper interface
object ConversationMapper {
    fun map(entity: ConversationEntity) = ConversationDTO(
        id = entity.id!!,
        topic = entity.topic,
        /* ... */
    )
}
```

## Enforced by

`com.ord.architecture.TestConventionRules` (runs in `AllTestsSuite`). Checks every `*Mapper` class in a `model/` or `models/` package. Code that broke the rule before it was enforced is listed as `KnownViolations` in that test. The list may only shrink: never add an entry to make new code pass.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
