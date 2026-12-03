package com.example.chatbotSpringBoot.conversation.domain.port.out;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository {

    Conversation save(Conversation conversation);

    Optional<Conversation> findById(ConversationId id);

    List<Conversation> findAll();

    List<Conversation> findByUserId(UserId userId);

    Optional<Conversation> findActiveByUserId(UserId userId);

    List<Conversation> findNudgeCandidates(Instant nudgeThreshold, Instant closeThreshold, int limit);

    List<Conversation> findCloseCandidates(Instant closeThreshold, int limit);
}
