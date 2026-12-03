package com.example.chatbotSpringBoot.conversation.domain.exception;

public class ConversationClosedException extends InvalidConversationException {

    public ConversationClosedException() {
        super("La conversación está cerrada y no admite mensajes");
    }
}
