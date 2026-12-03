package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.persistence;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RepositoryRestResource(exported = false)
interface SpringDataConversationRepository extends JpaRepository<ConversationJpaEntity, UUID> {

    @EntityGraph(attributePaths = "messages")
    Optional<ConversationJpaEntity> findWithMessagesById(UUID id);

    @EntityGraph(attributePaths = "messages")
    List<ConversationJpaEntity> findAllByOrderByUpdatedAtDesc();

    @EntityGraph(attributePaths = "messages")
    List<ConversationJpaEntity> findByUserIdOrderByUpdatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = "messages")
    Optional<ConversationJpaEntity> findFirstByUserIdAndStatusOrderByCreatedAtDesc(
            UUID userId,
            ConversationStatus status
    );

    @Query("""
            select c from ConversationJpaEntity c
            where c.status = :status
              and c.nudgeSentAt is null
              and c.lastUserMessageAt is not null
              and c.lastUserMessageAt <= :nudgeThreshold
              and c.lastUserMessageAt > :closeThreshold
            order by c.lastUserMessageAt asc
            """)
    List<ConversationJpaEntity> findNudgeCandidates(
            @Param("status") ConversationStatus status,
            @Param("nudgeThreshold") Instant nudgeThreshold,
            @Param("closeThreshold") Instant closeThreshold,
            Pageable pageable
    );

    @Query("""
            select c from ConversationJpaEntity c
            where c.status = :status
              and c.lastUserMessageAt is not null
              and c.lastUserMessageAt <= :closeThreshold
            order by c.lastUserMessageAt asc
            """)
    List<ConversationJpaEntity> findCloseCandidates(
            @Param("status") ConversationStatus status,
            @Param("closeThreshold") Instant closeThreshold,
            Pageable pageable
    );
}
