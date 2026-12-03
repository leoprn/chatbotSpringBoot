package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.persistence;

import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
class PostgresConversationRepositoryAdapter implements ConversationRepository {

    private final SpringDataConversationRepository jpaRepository;
    private final ConversationPersistenceMapper mapper;

    PostgresConversationRepositoryAdapter(
            SpringDataConversationRepository jpaRepository,
            ConversationPersistenceMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public Conversation save(Conversation conversation) {
        ConversationJpaEntity entity = jpaRepository.findWithMessagesById(conversation.getId().value())
                .map(existing -> syncManagedEntity(existing, conversation))
                .orElseGet(() -> mapper.toJpaEntity(conversation));

        try {
            ConversationJpaEntity saved = jpaRepository.saveAndFlush(entity);
            return mapper.toDomain(saved);
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException ex) {
            throw new ConcurrentConversationModificationException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Conversation> findById(ConversationId id) {
        return jpaRepository.findWithMessagesById(id.value())
                .map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Conversation> findAll() {
        return jpaRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Conversation> findByUserId(UserId userId) {
        return jpaRepository.findByUserIdOrderByUpdatedAtDesc(userId.value()).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Conversation> findActiveByUserId(UserId userId) {
        return jpaRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(
                        userId.value(),
                        ConversationStatus.ACTIVE
                )
                .map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Conversation> findNudgeCandidates(
            Instant nudgeThreshold,
            Instant closeThreshold,
            int limit
    ) {
        return jpaRepository.findNudgeCandidates(
                        ConversationStatus.ACTIVE,
                        nudgeThreshold,
                        closeThreshold,
                        PageRequest.of(0, limit)
                ).stream()
                .map(mapper::toDomainSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Conversation> findCloseCandidates(Instant closeThreshold, int limit) {
        return jpaRepository.findCloseCandidates(
                        ConversationStatus.ACTIVE,
                        closeThreshold,
                        PageRequest.of(0, limit)
                ).stream()
                .map(mapper::toDomainSummary)
                .toList();
    }

    private ConversationJpaEntity syncManagedEntity(
            ConversationJpaEntity existing,
            Conversation domain
    ) {
        if (existing.getVersion() != domain.getVersion()) {
            throw new ConcurrentConversationModificationException();
        }

        existing.updateFromDomain(
                domain.getTitle().value(),
                domain.getStatus(),
                domain.getUpdatedAt(),
                domain.getLastUserMessageAt(),
                domain.getNudgeSentAt(),
                domain.getClosedAt()
        );

        Set<UUID> existingMessageIds = existing.getMessages().stream()
                .map(MessageJpaEntity::getId)
                .collect(Collectors.toSet());

        for (Message message : domain.getMessages()) {
            if (!existingMessageIds.contains(message.getId().value())) {
                existing.addMessage(new MessageJpaEntity(
                        message.getId().value(),
                        message.getRole(),
                        message.getKind(),
                        message.getContent(),
                        message.getCreatedAt()
                ));
            }
        }
        return existing;
    }
}
