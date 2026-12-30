package com.ord.features.game.variants.conversation_round.ai

import com.ord.shared.utils.OrdJsonMapper

/**
 * Text written by the learner, as one quoted line. It cannot start a new prompt section, and it cannot contain a
 * `{{placeholder}}`, which [com.ord.shared.prompts.Prompt] would fill in or reject.
 */
fun String.toPromptData(): String =
    OrdJsonMapper.instance.writeValueAsString(this.replace("{", "(").replace("}", ")"))

fun List<String>.toNumberedPromptData(): String =
    if (isEmpty()) "NONE" else mapIndexed { index, item -> "${index + 1}. $item" }.joinToString("\n")
