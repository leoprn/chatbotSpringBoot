package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;

import java.util.Objects;

public record SendMessageCommand(
        ConversationId conversationId,
        UserId userId,
        String content
) {

    public SendMessageCommand {
        Objects.requireNonNull(conversationId, "conversationId es obligatorio");
        Objects.requireNonNull(userId, "userId es obligatorio");
    }
}
