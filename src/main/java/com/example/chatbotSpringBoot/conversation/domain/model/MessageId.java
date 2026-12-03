package com.example.chatbotSpringBoot.conversation.domain.model;

import java.util.Objects;
import java.util.UUID;

public record MessageId(UUID value) {

    public MessageId {
        Objects.requireNonNull(value, "El id del mensaje no puede ser nulo");
    }

    public static MessageId generate() {
        return new MessageId(UUID.randomUUID());
    }
}
