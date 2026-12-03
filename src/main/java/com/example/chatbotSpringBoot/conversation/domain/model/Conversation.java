package com.example.chatbotSpringBoot.conversation.domain.model;

import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationClosedException;
import com.example.chatbotSpringBoot.conversation.domain.exception.InvalidConversationException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Conversation {

    private final ConversationId id;
    private final UserId userId;
    private ConversationTitle title;
    private ConversationStatus status;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant lastUserMessageAt;
    private Instant nudgeSentAt;
    private Instant closedAt;
    private final List<Message> messages;
    private final long version;

    private Conversation(
            ConversationId id,
            UserId userId,
            ConversationTitle title,
            ConversationStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant lastUserMessageAt,
            Instant nudgeSentAt,
            Instant closedAt,
            List<Message> messages,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "El id de la conversación es obligatorio");
        this.userId = Objects.requireNonNull(userId, "El userId de la conversación es obligatorio");
        this.title = Objects.requireNonNull(title, "El título de la conversación es obligatorio");
        this.status = Objects.requireNonNull(status, "El estado de la conversación es obligatorio");
        this.createdAt = Objects.requireNonNull(createdAt, "La fecha de creación es obligatoria");
        this.updatedAt = Objects.requireNonNull(updatedAt, "La fecha de actualización es obligatoria");
        this.lastUserMessageAt = lastUserMessageAt;
        this.nudgeSentAt = nudgeSentAt;
        this.closedAt = closedAt;
        this.messages = new ArrayList<>(Objects.requireNonNull(messages, "La lista de mensajes no puede ser nula"));
        this.version = version;
    }

    public static Conversation start(UserId userId, ConversationTitle title, Instant now) {
        Objects.requireNonNull(now, "El instante de creación es obligatorio");
        return new Conversation(
                ConversationId.generate(),
                userId,
                title != null ? title : ConversationTitle.defaultTitle(),
                ConversationStatus.ACTIVE,
                now,
                now,
                null,
                null,
                null,
                List.of(),
                0L
        );
    }

    public static Conversation reconstitute(
            ConversationId id,
            UserId userId,
            ConversationTitle title,
            ConversationStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant lastUserMessageAt,
            Instant nudgeSentAt,
            Instant closedAt,
            List<Message> messages,
            long version
    ) {
        return new Conversation(
                id,
                userId,
                title,
                status,
                createdAt,
                updatedAt,
                lastUserMessageAt,
                nudgeSentAt,
                closedAt,
                messages,
                version
        );
    }

    public Message addUserMessage(String content, Instant now) {
        ensureActive();
        Message message = appendMessage(MessageRole.USER, MessageKind.CHAT, content, now);
        this.lastUserMessageAt = now;
        this.nudgeSentAt = null;
        return message;
    }

    public Message addAssistantMessage(String content, Instant now) {
        ensureActive();
        return appendMessage(MessageRole.ASSISTANT, MessageKind.CHAT, content, now);
    }

    public Message nudge(Instant now, String content) {
        ensureActive();
        if (nudgeSentAt != null) {
            throw new InvalidConversationException(
                    "Ya se envió el recordatorio de inactividad en este ciclo"
            );
        }
        Message message = appendMessage(MessageRole.ASSISTANT, MessageKind.NUDGE, content, now);
        this.nudgeSentAt = now;
        return message;
    }

    public Message close(Instant now, String farewellContent) {
        ensureActive();
        Message message = appendMessage(MessageRole.ASSISTANT, MessageKind.FAREWELL, farewellContent, now);
        this.status = ConversationStatus.CLOSED;
        this.closedAt = now;
        return message;
    }

    public void rename(ConversationTitle newTitle, Instant now) {
        ensureActive();
        this.title = Objects.requireNonNull(newTitle, "El nuevo título es obligatorio");
        this.updatedAt = Objects.requireNonNull(now, "El instante es obligatorio");
    }

    private Message appendMessage(MessageRole role, MessageKind kind, String content, Instant now) {
        Objects.requireNonNull(now, "El instante del mensaje es obligatorio");
        Message message = Message.create(role, kind, content, now);
        this.messages.add(message);
        this.updatedAt = now;
        return message;
    }

    private void ensureActive() {
        if (this.status != ConversationStatus.ACTIVE) {
            throw new ConversationClosedException();
        }
    }

    public ConversationId getId() {
        return id;
    }

    public UserId getUserId() {
        return userId;
    }

    public ConversationTitle getTitle() {
        return title;
    }

    public ConversationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getLastUserMessageAt() {
        return lastUserMessageAt;
    }

    public Instant getNudgeSentAt() {
        return nudgeSentAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public List<Message> getMessages() {
        return Collections.unmodifiableList(messages);
    }

    public long getVersion() {
        return version;
    }
}
