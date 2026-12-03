package com.example.chatbotSpringBoot.conversation.domain.model;

import java.util.Objects;
import java.util.UUID;

public record UserId(UUID value) {

    public UserId {
        Objects.requireNonNull(value, "El userId no puede ser nulo");
    }

    public static UserId generate() {
        return new UserId(UUID.randomUUID());
    }

    public static UserId from(String rawId) {
        return new UserId(UUID.fromString(rawId));
    }
}
