package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.UserId;

import java.util.Objects;

public record CreateConversationCommand(UserId userId, String title) {

    public CreateConversationCommand {
        Objects.requireNonNull(userId, "userId es obligatorio");
    }
}
