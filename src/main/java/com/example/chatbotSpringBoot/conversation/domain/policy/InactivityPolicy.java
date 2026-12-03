package com.example.chatbotSpringBoot.conversation.domain.policy;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Política pura de inactividad. No conoce el scheduler, la base de datos ni Spring.
 */
public final class InactivityPolicy {

    private final Duration nudgeAfter;
    private final Duration closeAfter;

    public InactivityPolicy(Duration nudgeAfter, Duration closeAfter) {
        this.nudgeAfter = Objects.requireNonNull(nudgeAfter, "nudgeAfter es obligatorio");
        this.closeAfter = Objects.requireNonNull(closeAfter, "closeAfter es obligatorio");
        if (nudgeAfter.isNegative() || nudgeAfter.isZero()) {
            throw new IllegalArgumentException("nudgeAfter debe ser positivo");
        }
        if (closeAfter.compareTo(nudgeAfter) <= 0) {
            throw new IllegalArgumentException("closeAfter debe ser mayor que nudgeAfter");
        }
    }

    public InactivityDecision decide(Conversation conversation, Instant now) {
        Objects.requireNonNull(conversation, "conversation es obligatoria");
        Objects.requireNonNull(now, "now es obligatorio");

        if (conversation.getStatus() != ConversationStatus.ACTIVE) {
            return InactivityDecision.NONE;
        }

        Instant lastUserMessageAt = conversation.getLastUserMessageAt();
        if (lastUserMessageAt == null) {
            return InactivityDecision.NONE;
        }

        Duration idle = Duration.between(lastUserMessageAt, now);
        if (idle.isNegative()) {
            return InactivityDecision.NONE;
        }
        if (idle.compareTo(closeAfter) >= 0) {
            return InactivityDecision.CLOSE;
        }
        if (idle.compareTo(nudgeAfter) >= 0 && conversation.getNudgeSentAt() == null) {
            return InactivityDecision.NUDGE;
        }
        return InactivityDecision.NONE;
    }

    public Instant nudgeThreshold(Instant now) {
        return now.minus(nudgeAfter);
    }

    public Instant closeThreshold(Instant now) {
        return now.minus(closeAfter);
    }

    public Duration nudgeAfter() {
        return nudgeAfter;
    }

    public Duration closeAfter() {
        return closeAfter;
    }
}
