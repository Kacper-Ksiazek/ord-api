package com.ord.config

import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.shared.utils.data_classes.Percentage
import java.time.Duration

object GamesConfig {
    /**
     * Spaced repetition (Leitner boxes) of a single word.
     */
    object WordMastery {
        const val MAX_LEVEL = 5

        /** Level lost on an incorrect answer. */
        const val LEVELS_LOST_ON_INCORRECT = 2

        /** Days until the next review, indexed by the mastery level the word has just reached. */
        val REVIEW_INTERVAL_DAYS = intArrayOf(0, 1, 3, 7, 14, 30)
    }

    /** A few short cards built from one conversation. */
    object ConversationRound {
        const val MIN_CARDS = 3
        const val MAX_CARDS = 5

        /** Applies to FIX_MISTAKE and FILL_GAP separately, unless an AI card is missing and its place is free. */
        const val MAX_STORED_CARDS_PER_TYPE = 2

        /** How many mistakes and sentences the AI may choose from when it writes its cards. */
        const val MAX_AI_CANDIDATES = 5

        /** The round starts without AI cards when they take longer than this. */
        val AI_CARDS_TIMEOUT: Duration = Duration.ofSeconds(25)

        val AI_REVIEW_TIMEOUT: Duration = Duration.ofSeconds(60)

        /** Longer than [AI_REVIEW_TIMEOUT], so a check outlives its reservation only when the app was killed. */
        val CHECK_RESERVATION: Duration = Duration.ofSeconds(90)

        /** How often a repeated check looks for the result of the one in progress. */
        val CHECK_POLL_INTERVAL: Duration = Duration.ofMillis(300)
    }

    object GameScoring {
        object MaxScore {
            // All points here should be divisible by 100
            const val CROSSWORD = 1000
            const val WORDS_TYPING = 600
            const val SENTENCES_WRITING = 1300
            const val CONVERSATION_ROUND = 500

            fun getMaxScoreForGameType(gameType: GameType): Int {
                return when (gameType) {
                    GameType.CROSSWORD -> CROSSWORD
                    GameType.WORDS_TYPING -> WORDS_TYPING
                    GameType.SENTENCES_WRITING -> SENTENCES_WRITING
                    GameType.CONVERSATION_ROUND -> CONVERSATION_ROUND
                }
            }
        }

        object ModulesWeights {
            object Crossword {
                val QUESTIONS = Percentage(75.0)
                val FINAL_WORD = Percentage(25.0)
            }

            /**
             * Ratio of each evaluation criteria for each sentence
             */
            object SentencesWriting {
                val ANSWER_LENGTH = Percentage(35.0)
                val VOCABULARY = Percentage(50.0)
                val CORRECT_WORD_USAGE = Percentage(15.0)
            }
        }
    }
}