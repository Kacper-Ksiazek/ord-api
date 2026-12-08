# Plan: word mastery + activity XP (replaces word points and user activity logs)

Status: **proposal**, not implemented. UI preview: ord-frontend PR "progress demo" on `/landing-page-v2`.

## Why

**`user_activity_logs` is write-only.** No endpoint or query reads it, so its points are never
summed, and the frontend never shows them. The Home heatmap computes activity separately from
`words`, `conversation_messages` and `finished_games`.

Bugs in the current activity logs:

- **Wrong frequencies.** `WORDS_ADDED_IN_ONE_WEEK_50` is `DAILY`, so it can pay out up to 7×50 a
  week. `WORDS_COMPLETED_IN_ONE_DAY_10` is `WEEKLY`, so it pays out once a week instead of daily.
- **Inconsistent time windows.** The duplicate check uses a rolling 7 days, the threshold uses
  `date_trunc('week')`, and both depend on the database session time zone. Home uses UTC.
- **Race condition.** The code checks the count, then inserts, with no unique constraint.
  Concurrent requests award twice.
- **No link to the source.** There is no `game_id` or `word_id`, so a log row cannot explain what
  it was for or be made idempotent.
- **Enum explosion.** `<GAME>_COMPLETED_FLAWLESSLY/WITH_MISTAKES` puts game type and outcome in the
  enum name. The same enum mixes events and milestones.

**Word points have no meaning beyond the threshold.**

- **Unbounded.** The completion threshold is 7, but a word can reach 60 points.
- **No time dimension.** There is no review date and no decay, so a word stays "completed" forever.
- **"Most difficult" picks the wrong words.** It sorts by `ORDER BY points ASC`, which returns
  never-played words.
- **Matching by string.** Words are matched with `source_word = ANY(:origins)`, which is
  case-sensitive. A NOUN and a VERB with the same spelling share each other's scores.
- **No answer history.** Only the running total is stored.
- **Duplicated threshold.** The threshold is checked in 3 places.

**Unrelated bug found during the analysis:** `finishOngoingGame.kt` computes
`(score / maxScore).toFloat()` with integer division, so `accuracy` is almost always 0.

## Phase 0: quick fixes

- Fix the `accuracy` and `grade` integer division in `finishOngoingGame.kt`.

## Phase 1: word mastery (Leitner levels 0–5)

| Answer       | Word is due (`next_review_at <= now`)      | Word is not due       |
|--------------|--------------------------------------------|-----------------------|
| CORRECT      | `level + 1`                                | counters only         |
| HALF_CORRECT | same level, reschedule `next_review_at`    | counters only         |
| INCORRECT    | `max(level - 2, 0)`, `next_review_at = now` | same                  |

- Intervals: `[0, 1d, 3d, 7d, 14d, 30d]`. Level 5 means mastered.
- A level goes up only when the word is due. This stops players from grinding a word to "mastered"
  within an hour.

**Migrations (edited in place):**

- **V08** `word_progress`:
  - drop `points`, `completed_at` and `first_completed_at`
  - add `mastery_level SMALLINT CHECK (0..5)`, `correct_count`, `incorrect_count`,
    `last_reviewed_at`, `next_review_at` and `mastered_at`
  - index `(user_id, next_review_at)` and `(user_id, mastery_level)`
- **V09** `count_words_by_field`: switch from `first_completed_at` to `mastered_at`.
- **V10**:
  - add `ongoing_games.word_ids UUID[]`
  - add a `word_reviews` table: `word_id`, `user_id`, `finished_game_id`, `score`, `level_before`,
    `level_after`, `created_at`
  - add the `word_answer_score` enum in V03
- **V16**: adjust the `word_progress` seed.

**Code:**

- `GamesConfig.WordPoints` becomes `GamesConfig.WordMastery`, and `WordAnswerScore.dbPoints` is
  removed.
- `applyScoreDelta` becomes a pure `applyReview(progress, score, now)`.
- A single `isMastered()` replaces the 3 copies of the threshold.
- `getWordsForGame` returns `GameWord(id, sourceWord)`. Selection order: due first, then lowest
  level, then random fill.
- Games store `word_ids`. `recordReviews` maps `lowercase(sourceWord) → wordId` within the game's
  own words only, and writes `word_progress` and `word_reviews` in one transaction.
- "Most difficult" ranks by error rate and ignores never-reviewed words.
- 🌍 `WordProgressDTO`: `masteryLevel`, `isMastered`, `isDue`, `nextReviewAt`, `lastReviewedAt`,
  `correctCount`, `incorrectCount`, `masteredAt`.
- 🌍 Word list filters: `completed` is replaced by `mastered` and `due`.

## Phase 2: `activity_events` + `user_achievements`

**Migrations:**

- **V03**: replace `user_activity_type` with `activity_event_kind`: `GAME_COMPLETED`, `WORD_ADDED`,
  `WORD_MASTERED`, `ACHIEVEMENT_UNLOCKED`.
- **V04**: add `users.timezone VARCHAR(64) NOT NULL DEFAULT 'UTC'`. The frontend sends the
  browser's `Intl` time zone.
- **V12** (rewritten):
  - `activity_events (user_id, language, kind, source_id, xp, metadata JSONB, local_date, created_at)`
    with `UNIQUE (kind, source_id)`
  - `user_achievements (user_id, language, code VARCHAR, period_key, unlocked_at)` with
    `UNIQUE (user_id, language, code, period_key)`

**XP** (values to confirm):

- `GAME_COMPLETED`: `50 × grade × difficulty`
  - grade: S 2.0, A 1.5, B 1.2, C 1.0, D 0.5
  - difficulty: EASY 1.0, MEDIUM 1.25, HARD 1.5
- `WORD_MASTERED`: 20.
- `WORD_ADDED`: 0, so adding words is not an XP farm.
- `GAME_QUIT` is dropped. `finished_games.result` already records it.

**Achievements:**

- `period_key` is computed in the user's time zone, for example `2026-11-28` or `2026-W48`.
- `INSERT … ON CONFLICT DO NOTHING RETURNING id` grants the bonus XP only when a row was actually
  inserted. This removes the race condition by construction.

## Phase 3: exposure

- 🌍 `GET /progress/overview?language=` returns:
  - `xp`: total, today, level and progress to the next level
  - `streak`: current, longest and whether the user is active today
  - `mastery`: distribution, due today and mastered count
  - `achievements`: current day and week, with progress
- 🌍 `GET /progress/events` returns the paginated activity feed.
- 🌍 `GET /words/{id}/reviews` returns a word's review history.

## Testing

- `TestProgressController`, registered in `AllTestsSuite`.
- Update the game and word controller tests.
- Kotest unit tests for `applyReview`, `XpCalculator` and `period_key`.
- Re-export OpenAPI after each phase.
- Editing existing migrations needs a local and CI database reset (Flyway checksums).

## Open questions

- XP values and the level curve (proposed: `100 × n^1.5`).
- Move the Home heatmap to `activity_events`, or keep the current `UNION`? Messages are not events.
