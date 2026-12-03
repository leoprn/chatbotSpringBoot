package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;

public interface GetConversationUseCase {

    Conversation execute(ConversationId conversationId, UserId userId);
}
