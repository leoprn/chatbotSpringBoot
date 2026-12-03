package com.example.chatbotSpringBoot.conversation.domain.model;

import java.util.Objects;
import java.util.UUID;

public record ConversationId(UUID value) {

    public ConversationId {
        Objects.requireNonNull(value, "El id de la conversación no puede ser nulo");
    }

    public static ConversationId generate() {
        return new ConversationId(UUID.randomUUID());
    }

    public static ConversationId from(String rawId) {
        return new ConversationId(UUID.fromString(rawId));
    }
}
