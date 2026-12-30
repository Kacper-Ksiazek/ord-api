package com.ord.controllers.games.conversation_round_game

import com.ord.features.conversation.models.conversation_ai_message_learning_tips.ConversationAIMessageLearningTipsMapper
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisMapper
import com.ord.features.conversation.repositories.ConversationAIMessageLearningTipsRepository
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import com.ord.features.conversation.repositories.ConversationUserMessageAnalysisRepository

class ConversationRoundTestRepositories(
    val conversations: ConversationRepository,
    val messages: ConversationMessageRepository,
    val analyses: ConversationUserMessageAnalysisRepository,
    val learningTips: ConversationAIMessageLearningTipsRepository,
    val analysisMapper: ConversationUserMessageAnalysisMapper,
    val learningTipsMapper: ConversationAIMessageLearningTipsMapper
)
