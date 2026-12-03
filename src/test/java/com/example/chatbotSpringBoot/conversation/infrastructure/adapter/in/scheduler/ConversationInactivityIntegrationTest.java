package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.scheduler;

import com.example.chatbotSpringBoot.conversation.application.port.in.InactivityReport;
import com.example.chatbotSpringBoot.conversation.application.port.in.ProcessInactivityUseCase;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageKind;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ConversationInactivityIntegrationTest {

    @Autowired
    private ProcessInactivityUseCase processInactivityUseCase;

    @Autowired
    private ConversationRepository conversationRepository;

    @Test
    void shouldPersistNudgeForConversationIdleForThirteenMinutes() {
        Conversation conversation = persistIdleConversation(Duration.ofMinutes(13));

        InactivityReport report = processInactivityUseCase.execute();

        assertThat(report.nudged()).isGreaterThanOrEqualTo(1);
        Conversation reloaded = conversationRepository.findById(conversation.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ConversationStatus.ACTIVE);
        assertThat(reloaded.getNudgeSentAt()).isNotNull();
        assertThat(reloaded.getMessages().getLast().getKind()).isEqualTo(MessageKind.NUDGE);
        assertThat(reloaded.getMessages().getLast().getContent()).isEqualTo("¿Necesitas ayuda con algo más?");
    }

    @Test
    void shouldCloseConversationIdleForSixteenMinutesAndPersistFarewell() {
        Conversation conversation = persistIdleConversation(Duration.ofMinutes(16));

        InactivityReport report = processInactivityUseCase.execute();

        assertThat(report.closed()).isGreaterThanOrEqualTo(1);
        Conversation reloaded = conversationRepository.findById(conversation.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ConversationStatus.CLOSED);
        assertThat(reloaded.getClosedAt()).isNotNull();
        assertThat(reloaded.getMessages().getLast().getKind()).isEqualTo(MessageKind.FAREWELL);
        assertThat(reloaded.getMessages().getLast().getContent())
                .isEqualTo("Ha sido un placer ayudarte. ¡Hasta pronto!");
    }

    @Test
    void shouldNotTouchRecentConversation() {
        Conversation conversation = persistIdleConversation(Duration.ofMinutes(1));

        processInactivityUseCase.execute();

        Conversation reloaded = conversationRepository.findById(conversation.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ConversationStatus.ACTIVE);
        assertThat(reloaded.getNudgeSentAt()).isNull();
        assertThat(reloaded.getMessages()).hasSize(1);
    }

    @Test
    void shouldRejectStaleWriteWithOptimisticLocking() {
        Instant now = Instant.now();
        Conversation saved = conversationRepository.save(Conversation.start(
                UserId.generate(),
                ConversationTitle.of("OCC"),
                now
        ));
        Conversation firstReader = conversationRepository.findById(saved.getId()).orElseThrow();
        Conversation staleReader = conversationRepository.findById(saved.getId()).orElseThrow();

        firstReader.addUserMessage("Primera escritura", now);
        conversationRepository.save(firstReader);

        staleReader.addUserMessage("Escritura obsoleta", now);

        assertThatThrownBy(() -> conversationRepository.save(staleReader))
                .isInstanceOf(ConcurrentConversationModificationException.class);
    }

    private Conversation persistIdleConversation(Duration idle) {
        Instant lastUserMessageAt = Instant.now().minus(idle);
        Conversation conversation = Conversation.start(
                UserId.generate(),
                ConversationTitle.of("Inactividad"),
                lastUserMessageAt
        );
        conversation.addUserMessage("Hola", lastUserMessageAt);
        return conversationRepository.save(conversation);
    }
}
