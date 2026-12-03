package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.persistence;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "conversations",
        indexes = @Index(
                name = "idx_conversations_status_last_user_message",
                columnList = "status, last_user_message_at"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ConversationJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "active_user_id", unique = true)
    private UUID activeUserId;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ConversationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "last_user_message_at")
    private Instant lastUserMessageAt;

    @Column(name = "nudge_sent_at")
    private Instant nudgeSentAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @OneToMany(
            mappedBy = "conversation",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @OrderBy("createdAt ASC")
    private List<MessageJpaEntity> messages = new ArrayList<>();

    ConversationJpaEntity(
            UUID id,
            UUID userId,
            String title,
            ConversationStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant lastUserMessageAt,
            Instant nudgeSentAt,
            Instant closedAt
    ) {
        this.id = id;
        this.userId = userId;
        this.activeUserId = status == ConversationStatus.ACTIVE ? userId : null;
        this.title = title;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.lastUserMessageAt = lastUserMessageAt;
        this.nudgeSentAt = nudgeSentAt;
        this.closedAt = closedAt;
    }

    void updateFromDomain(
            String title,
            ConversationStatus status,
            Instant updatedAt,
            Instant lastUserMessageAt,
            Instant nudgeSentAt,
            Instant closedAt
    ) {
        this.title = title;
        this.status = status;
        this.activeUserId = status == ConversationStatus.ACTIVE ? userId : null;
        this.updatedAt = updatedAt;
        this.lastUserMessageAt = lastUserMessageAt;
        this.nudgeSentAt = nudgeSentAt;
        this.closedAt = closedAt;
    }

    void addMessage(MessageJpaEntity message) {
        this.messages.add(message);
        message.assignConversation(this);
    }
}
