package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.InactivityReport;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageKind;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.policy.InactivityPolicy;
import com.example.chatbotSpringBoot.conversation.support.InMemoryConversationRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ProcessInactivityServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String NUDGE = "¿Necesitas ayuda con algo más?";
    private static final String FAREWELL = "Ha sido un placer ayudarte. ¡Hasta pronto!";
    private static final InactivityPolicy POLICY = new InactivityPolicy(
            Duration.ofMinutes(12),
            Duration.ofMinutes(15)
    );

    @Test
    void shouldNudgeAndCloseOnlyConversationsThatCrossedTheirThreshold() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation toNudge = idleConversation("nudge", Duration.ofMinutes(13));
        Conversation toClose = idleConversation("close", Duration.ofMinutes(16));
        Conversation recent = idleConversation("recent", Duration.ofMinutes(5));
        Conversation alreadyNudged = idleConversation("nudged", Duration.ofMinutes(13));
        alreadyNudged.nudge(NOW.minus(Duration.ofMinutes(1)), NUDGE);

        repository.save(toNudge);
        repository.save(toClose);
        repository.save(recent);
        repository.save(alreadyNudged);

        ProcessInactivityService service = service(repository);
        InactivityReport report = service.execute();

        assertThat(report.nudged()).isEqualTo(1);
        assertThat(report.closed()).isEqualTo(1);
        assertThat(report.conflicts()).isZero();

        assertThat(toNudge.getStatus()).isEqualTo(ConversationStatus.ACTIVE);
        assertThat(toNudge.getNudgeSentAt()).isEqualTo(NOW);
        assertThat(lastMessage(toNudge).getKind()).isEqualTo(MessageKind.NUDGE);
        assertThat(lastMessage(toNudge).getContent()).isEqualTo(NUDGE);

        assertThat(toClose.getStatus()).isEqualTo(ConversationStatus.CLOSED);
        assertThat(toClose.getClosedAt()).isEqualTo(NOW);
        assertThat(lastMessage(toClose).getKind()).isEqualTo(MessageKind.FAREWELL);
        assertThat(lastMessage(toClose).getContent()).isEqualTo(FAREWELL);

        assertThat(recent.getMessages()).hasSize(1);
        assertThat(alreadyNudged.getMessages()).hasSize(2);
    }

    @Test
    void shouldBeIdempotentAcrossRuns() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        repository.save(idleConversation("nudge", Duration.ofMinutes(13)));
        repository.save(idleConversation("close", Duration.ofMinutes(16)));

        ProcessInactivityService service = service(repository);

        assertThat(service.execute()).isEqualTo(new InactivityReport(1, 1, 0));
        assertThat(service.execute()).isEqualTo(new InactivityReport(0, 0, 0));
    }

    @Test
    void shouldCountConflictsAndContinueWithTheRest() {
        FailingRepository repository = new FailingRepository();
        repository.save(idleConversation("nudge", Duration.ofMinutes(13)));
        repository.failOnSave = true;

        InactivityReport report = service(repository).execute();

        assertThat(report.nudged()).isZero();
        assertThat(report.conflicts()).isEqualTo(1);
    }

    private ProcessInactivityService service(InMemoryConversationRepository repository) {
        return new ProcessInactivityService(
                repository,
                POLICY,
                NUDGE,
                FAREWELL,
                100,
                CLOCK
        );
    }

    private Conversation idleConversation(String name, Duration idle) {
        Instant lastUserMessageAt = NOW.minus(idle);
        Conversation conversation = Conversation.start(
                UserId.generate(),
                ConversationTitle.of(name),
                lastUserMessageAt
        );
        conversation.addUserMessage("Hola", lastUserMessageAt);
        return conversation;
    }

    private Message lastMessage(Conversation conversation) {
        return conversation.getMessages().getLast();
    }

    private static class FailingRepository extends InMemoryConversationRepository {
        private boolean failOnSave;

        @Override
        public Conversation save(Conversation conversation) {
            if (failOnSave) {
                throw new ConcurrentConversationModificationException();
            }
            return super.save(conversation);
        }
    }
}
