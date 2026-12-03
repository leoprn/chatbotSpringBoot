package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.InactivityReport;
import com.example.chatbotSpringBoot.conversation.application.port.in.ProcessInactivityUseCase;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.exception.InvalidConversationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.policy.InactivityDecision;
import com.example.chatbotSpringBoot.conversation.domain.policy.InactivityPolicy;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public class ProcessInactivityService implements ProcessInactivityUseCase {

    private final ConversationRepository conversationRepository;
    private final InactivityPolicy policy;
    private final String nudgeMessage;
    private final String farewellMessage;
    private final int batchSize;
    private final Clock clock;

    public ProcessInactivityService(
            ConversationRepository conversationRepository,
            InactivityPolicy policy,
            String nudgeMessage,
            String farewellMessage,
            int batchSize,
            Clock clock
    ) {
        this.conversationRepository = Objects.requireNonNull(
                conversationRepository,
                "conversationRepository es obligatorio"
        );
        this.policy = Objects.requireNonNull(policy, "policy es obligatoria");
        this.nudgeMessage = Objects.requireNonNull(nudgeMessage, "nudgeMessage es obligatorio");
        this.farewellMessage = Objects.requireNonNull(farewellMessage, "farewellMessage es obligatorio");
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize debe ser mayor que cero");
        }
        this.batchSize = batchSize;
        this.clock = Objects.requireNonNull(clock, "clock es obligatorio");
    }

    @Override
    public InactivityReport execute() {
        Instant now = clock.instant();
        int nudged = 0;
        int closed = 0;
        int conflicts = 0;

        for (Conversation conversation : conversationRepository.findNudgeCandidates(
                policy.nudgeThreshold(now),
                policy.closeThreshold(now),
                batchSize
        )) {
            try {
                if (policy.decide(conversation, now) == InactivityDecision.NUDGE) {
                    conversation.nudge(now, nudgeMessage);
                    conversationRepository.save(conversation);
                    nudged++;
                }
            } catch (ConcurrentConversationModificationException | InvalidConversationException ex) {
                conflicts++;
            }
        }

        for (Conversation conversation : conversationRepository.findCloseCandidates(
                policy.closeThreshold(now),
                batchSize
        )) {
            try {
                if (policy.decide(conversation, now) == InactivityDecision.CLOSE) {
                    conversation.close(now, farewellMessage);
                    conversationRepository.save(conversation);
                    closed++;
                }
            } catch (ConcurrentConversationModificationException | InvalidConversationException ex) {
                conflicts++;
            }
        }

        return new InactivityReport(nudged, closed, conflicts);
    }
}
