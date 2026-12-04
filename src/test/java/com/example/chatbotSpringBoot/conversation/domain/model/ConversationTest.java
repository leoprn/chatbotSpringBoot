package com.example.chatbotSpringBoot.conversation.domain.model;

import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationClosedException;
import com.example.chatbotSpringBoot.conversation.domain.exception.InvalidConversationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final UserId USER_ID = UserId.from("11111111-1111-1111-1111-111111111111");

    @Test
    void shouldStartActiveConversationWithDefaultTitleWhenBlank() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("   "), NOW);

        assertThat(conversation.getId()).isNotNull();
        assertThat(conversation.getUserId()).isEqualTo(USER_ID);
        assertThat(conversation.getTitle().value()).isEqualTo(ConversationTitle.DEFAULT_TITLE);
        assertThat(conversation.getStatus()).isEqualTo(ConversationStatus.ACTIVE);
        assertThat(conversation.getMessages()).isEmpty();
        assertThat(conversation.getCreatedAt()).isEqualTo(NOW);
        assertThat(conversation.getLastUserMessageAt()).isNull();
        assertThat(conversation.getVersion()).isZero();
    }

    @Test
    void shouldRejectTitleExceedingMaxLength() {
        String tooLongTitle = "a".repeat(ConversationTitle.MAX_LENGTH + 1);

        assertThatThrownBy(() -> ConversationTitle.of(tooLongTitle))
                .isInstanceOf(InvalidConversationException.class)
                .hasMessageContaining(String.valueOf(ConversationTitle.MAX_LENGTH));
    }

    @Test
    void shouldAppendUserAndAssistantMessagesWhenActive() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Mi chat"), NOW);

        Message userMsg = conversation.addUserMessage("Hola chatbot", NOW);
        Message assistantMsg = conversation.addAssistantMessage("¡Hola! ¿En qué te ayudo?", NOW);

        assertThat(conversation.getMessages()).hasSize(2);
        assertThat(userMsg.getRole()).isEqualTo(MessageRole.USER);
        assertThat(userMsg.getKind()).isEqualTo(MessageKind.CHAT);
        assertThat(assistantMsg.getRole()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(conversation.getLastUserMessageAt()).isEqualTo(NOW);
    }

    @Test
    void shouldNudgeOnlyOncePerInactivityCycle() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Chat"), NOW);
        conversation.addUserMessage("Hola", NOW);

        Message nudge = conversation.nudge(NOW.plusSeconds(60), "¿Necesitas algo más?");

        assertThat(nudge.getKind()).isEqualTo(MessageKind.NUDGE);
        assertThat(conversation.getNudgeSentAt()).isEqualTo(NOW.plusSeconds(60));
        assertThatThrownBy(() -> conversation.nudge(NOW.plusSeconds(120), "Otra vez"))
                .isInstanceOf(InvalidConversationException.class)
                .hasMessageContaining("recordatorio");
    }

    @Test
    void shouldResetNudgeWhenUserWritesAgain() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Chat"), NOW);
        conversation.addUserMessage("Hola", NOW);
        conversation.nudge(NOW.plusSeconds(60), "¿Necesitas algo más?");

        conversation.addUserMessage("Sí, otra pregunta", NOW.plusSeconds(120));

        assertThat(conversation.getNudgeSentAt()).isNull();
        assertThat(conversation.getLastUserMessageAt()).isEqualTo(NOW.plusSeconds(120));
    }

    @Test
    void shouldCloseConversationAndRejectFurtherMessages() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Chat"), NOW);
        conversation.addUserMessage("Hola", NOW);

        Message farewell = conversation.close(NOW.plusSeconds(900), "Hasta pronto");

        assertThat(farewell.getKind()).isEqualTo(MessageKind.FAREWELL);
        assertThat(conversation.getStatus()).isEqualTo(ConversationStatus.CLOSED);
        assertThat(conversation.getClosedAt()).isEqualTo(NOW.plusSeconds(900));
        assertThatThrownBy(() -> conversation.addUserMessage("¿Seguís ahí?", NOW.plusSeconds(901)))
                .isInstanceOf(ConversationClosedException.class)
                .hasMessageContaining("cerrada");
    }

    @Test
    void shouldRejectClosingAnAlreadyClosedConversation() {
        Conversation conversation = Conversation.start(USER_ID, ConversationTitle.of("Chat"), NOW);
        conversation.addUserMessage("Hola", NOW);
        conversation.close(NOW.plusSeconds(900), "Hasta pronto");

        assertThatThrownBy(() -> conversation.close(NOW.plusSeconds(901), "Otra despedida"))
                .isInstanceOf(ConversationClosedException.class);
    }
}
