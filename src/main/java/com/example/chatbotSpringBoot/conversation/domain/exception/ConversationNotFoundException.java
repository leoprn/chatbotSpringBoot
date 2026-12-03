package com.example.chatbotSpringBoot.conversation.domain.exception;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;

public class ConversationNotFoundException extends RuntimeException {

    public ConversationNotFoundException(ConversationId id) {
        super("No se encontró la conversación con id: " + id.value());
    }
}
