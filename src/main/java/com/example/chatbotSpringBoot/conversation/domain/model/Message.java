package com.example.chatbotSpringBoot.conversation.domain.model;

import com.example.chatbotSpringBoot.conversation.domain.exception.InvalidConversationException;

import java.time.Instant;
import java.util.Objects;

public class Message {

    private final MessageId id;
    private final MessageRole role;
    private final MessageKind kind;
    private final String content;
    private final Instant createdAt;

    private Message(
            MessageId id,
            MessageRole role,
            MessageKind kind,
            String content,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "El id del mensaje es obligatorio");
        this.role = Objects.requireNonNull(role, "El rol del mensaje es obligatorio");
        this.kind = Objects.requireNonNull(kind, "El tipo de mensaje es obligatorio");
        if (content == null || content.isBlank()) {
            throw new InvalidConversationException("El contenido del mensaje no puede estar vacío");
        }
        this.content = content.trim();
        this.createdAt = Objects.requireNonNull(createdAt, "La fecha de creación del mensaje es obligatoria");
    }

    static Message create(MessageRole role, MessageKind kind, String content, Instant createdAt) {
        return new Message(MessageId.generate(), role, kind, content, createdAt);
    }

    public static Message reconstitute(
            MessageId id,
            MessageRole role,
            MessageKind kind,
            String content,
            Instant createdAt
    ) {
        return new Message(id, role, kind, content, createdAt);
    }

    public MessageId getId() {
        return id;
    }

    public MessageRole getRole() {
        return role;
    }

    public MessageKind getKind() {
        return kind;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
