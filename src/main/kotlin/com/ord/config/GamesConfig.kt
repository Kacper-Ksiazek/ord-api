package com.ord.config

import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.shared.utils.data_classes.Percentage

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

    object GameScoring {
        object MaxScore {
            // All points here should be divisible by 100
            const val CROSSWORD = 1000
            const val WORDS_TYPING = 600
            const val SENTENCES_WRITING = 1300

            fun getMaxScoreForGameType(gameType: GameType): Int {
                return when (gameType) {
                    GameType.CROSSWORD -> CROSSWORD
                    GameType.WORDS_TYPING -> WORDS_TYPING
                    GameType.SENTENCES_WRITING -> SENTENCES_WRITING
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