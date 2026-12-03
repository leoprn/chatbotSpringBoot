package com.example.chatbotSpringBoot.conversation.application.port.in;

public interface SendMessageUseCase {

    SendMessageResult execute(SendMessageCommand command);
}
