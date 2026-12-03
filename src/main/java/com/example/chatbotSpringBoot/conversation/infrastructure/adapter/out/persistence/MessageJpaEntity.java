package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.persistence;

import com.example.chatbotSpringBoot.conversation.domain.model.MessageKind;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class MessageJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ConversationJpaEntity conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MessageRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private MessageKind kind;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    MessageJpaEntity(
            UUID id,
            MessageRole role,
            MessageKind kind,
            String content,
            Instant createdAt
    ) {
        this.id = id;
        this.role = role;
        this.kind = kind;
        this.content = content;
        this.createdAt = createdAt;
    }

    void assignConversation(ConversationJpaEntity conversation) {
        this.conversation = conversation;
    }
}
