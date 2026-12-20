# Project only fields the screen renders

An aggregate or landing read that embeds another resource does not reuse that resource's list DTO. Define a dedicated type and select only the columns that type contains.

## Good

```kotlin
data class MasteryOverview(
    val distribution: List<Int>,
    val dueToday: Int,
    val masteredTotal: Int,
    val masteredThisWeek: Int,
)
```

```sql
SELECT COUNT(*) FILTER (WHERE wp.mastery_level = 0) AS level_0,
       COUNT(*) FILTER (WHERE wp.next_review_at < :dueBefore) AS due
FROM word_progress wp
    INNER JOIN words w ON w.id = wp.word_id
WHERE wp.user_id = :userId AND w.language = :language
```

## Bad

```kotlin
val dueWords: List<WordListItem>
```

The words list query joins banks and definitions, then the progress screen ignores those fields.
