package com.example.chatbotSpringBoot.conversation.support;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repositorio en memoria para tests de dominio y aplicación.
 * No simula OCC ni transacciones: para eso están los tests de integración.
 */
public class InMemoryConversationRepository implements ConversationRepository {

    private final Map<ConversationId, Conversation> store = new LinkedHashMap<>();

    @Override
    public Conversation save(Conversation conversation) {
        store.put(conversation.getId(), conversation);
        return conversation;
    }

    @Override
    public Optional<Conversation> findById(ConversationId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Conversation> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(Conversation::getUpdatedAt).reversed())
                .toList();
    }

    @Override
    public List<Conversation> findByUserId(UserId userId) {
        return store.values().stream()
                .filter(conversation -> conversation.getUserId().equals(userId))
                .sorted(Comparator.comparing(Conversation::getUpdatedAt).reversed())
                .toList();
    }

    @Override
    public Optional<Conversation> findActiveByUserId(UserId userId) {
        return store.values().stream()
                .filter(conversation -> conversation.getUserId().equals(userId))
                .filter(conversation -> conversation.getStatus() == ConversationStatus.ACTIVE)
                .findFirst();
    }

    @Override
    public List<Conversation> findNudgeCandidates(
            Instant nudgeThreshold,
            Instant closeThreshold,
            int limit
    ) {
        return store.values().stream()
                .filter(conversation -> conversation.getStatus() == ConversationStatus.ACTIVE)
                .filter(conversation -> conversation.getNudgeSentAt() == null)
                .filter(conversation -> conversation.getLastUserMessageAt() != null)
                .filter(conversation -> !conversation.getLastUserMessageAt().isAfter(nudgeThreshold))
                .filter(conversation -> conversation.getLastUserMessageAt().isAfter(closeThreshold))
                .sorted(Comparator.comparing(Conversation::getLastUserMessageAt))
                .limit(limit)
                .toList();
    }

    @Override
    public List<Conversation> findCloseCandidates(Instant closeThreshold, int limit) {
        return store.values().stream()
                .filter(conversation -> conversation.getStatus() == ConversationStatus.ACTIVE)
                .filter(conversation -> conversation.getLastUserMessageAt() != null)
                .filter(conversation -> !conversation.getLastUserMessageAt().isAfter(closeThreshold))
                .sorted(Comparator.comparing(Conversation::getLastUserMessageAt))
                .limit(limit)
                .toList();
    }
}
