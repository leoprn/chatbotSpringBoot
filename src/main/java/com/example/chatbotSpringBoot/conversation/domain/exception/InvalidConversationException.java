package com.example.chatbotSpringBoot.conversation.domain.exception;

public class InvalidConversationException extends RuntimeException {

    public InvalidConversationException(String message) {
        super(message);
    }
}
