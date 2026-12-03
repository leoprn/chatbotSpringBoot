package com.example.chatbotSpringBoot.conversation.domain.policy;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InactivityPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final UserId USER_ID = UserId.from("11111111-1111-1111-1111-111111111111");
    private static final InactivityPolicy POLICY = new InactivityPolicy(
            Duration.ofMinutes(12),
            Duration.ofMinutes(15)
    );

    @Test
    void shouldDoNothingWhenUserNeverWrote() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Chat"), NOW);

        assertThat(POLICY.decide(conversation, NOW.plus(Duration.ofMinutes(30))))
                .isEqualTo(InactivityDecision.NONE);
    }

    @Test
    void shouldDoNothingBeforeNudgeThreshold() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(11));

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.NONE);
    }

    @Test
    void shouldNudgeAtTwelveMinutes() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(12));

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.NUDGE);
    }

    @Test
    void shouldNotNudgeTwiceInSameCycle() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(13));
        conversation.nudge(NOW.minus(Duration.ofMinutes(1)), "¿Necesitas algo más?");

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.NONE);
    }

    @Test
    void shouldCloseAtFifteenMinutesEvenIfNudgeWasSent() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(15));
        conversation.nudge(NOW.minus(Duration.ofMinutes(3)), "¿Necesitas algo más?");

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.CLOSE);
    }

    @Test
    void shouldDoNothingForClosedConversation() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(20));
        conversation.close(NOW.minus(Duration.ofMinutes(1)), "Hasta pronto");

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.NONE);
    }

    @Test
    void shouldDoNothingWhenLastUserMessageIsInTheFuture() {
        Conversation conversation = conversationIdleFor(Duration.ofMinutes(-5));

        assertThat(POLICY.decide(conversation, NOW)).isEqualTo(InactivityDecision.NONE);
    }

    @Test
    void shouldRejectInvalidThresholds() {
        assertThatThrownBy(() -> new InactivityPolicy(Duration.ofMinutes(0), Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InactivityPolicy(Duration.ofMinutes(15), Duration.ofMinutes(12)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Conversation conversationIdleFor(Duration idle) {
        Instant lastUserMessageAt = NOW.minus(idle);
        Conversation conversation = Conversation.start(
                USER_ID,
                ConversationTitle.of("Chat"),
                lastUserMessageAt
        );
        conversation.addUserMessage("Hola", lastUserMessageAt);
        return conversation;
    }
}
