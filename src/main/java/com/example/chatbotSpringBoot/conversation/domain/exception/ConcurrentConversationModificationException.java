package com.example.chatbotSpringBoot.conversation.domain.exception;

public class ConcurrentConversationModificationException extends RuntimeException {

    public ConcurrentConversationModificationException() {
        super("La conversación fue modificada por otra petición. Reintentá la operación.");
    }
}
