# Hold one R2DBC connection per request

Inside one HTTP request, run repository queries one after another so the request holds a single pooled connection. Give a section its own endpoint only when that section must render without waiting for the rest of the screen.

## Good

```kotlin
progressRepository.loadXpTotals(userId, language, today)
    .flatMap { xpTotals ->
        progressRepository.loadXpPerDay(userId, language).collectList()
            .flatMap { xpPerDay ->
                progressRepository.loadMastery(userId, language, endOfToday)
                    .map { mastery -> toOverview(xpTotals, xpPerDay, mastery) }
            }
    }
```

`GET /api/v1/progress/events` is a second request with its own queries.

## Bad

```kotlin
Mono.zip(
    progressRepository.loadXpTotals(...),
    progressRepository.loadXpPerDay(...).collectList(),
    progressRepository.loadMastery(...),
    progressRepository.countEvents(...),
)
```

One overview request checks out four connections. The default pool has ten.
