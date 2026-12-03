package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;

public interface CreateConversationUseCase {

    Conversation execute(CreateConversationCommand command);
}
