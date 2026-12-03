package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageCommand;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageResult;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationClosedException;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationNotFoundException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageRole;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.LlmChatPort;
import com.example.chatbotSpringBoot.conversation.support.InMemoryConversationRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SendMessageServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UserId USER_ID = UserId.from("11111111-1111-1111-1111-111111111111");

    @Test
    void shouldAppendUserMessageCallLlmAndPersistAssistantReply() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation existing = Conversation.start(USER_ID, ConversationTitle.of("Chat DDD"), NOW);
        repository.save(existing);

        LlmChatPort fakeLlm = history -> {
            assertThat(history).hasSize(1);
            assertThat(history.getFirst().getRole()).isEqualTo(MessageRole.USER);
            assertThat(history.getFirst().getContent()).isEqualTo("Hola modelo");
            return "Hola, soy el LLM local";
        };

        SendMessageService service = new SendMessageService(repository, fakeLlm, CLOCK);

        SendMessageResult result = service.execute(
                new SendMessageCommand(existing.getId(), USER_ID, "Hola modelo")
        );

        assertThat(result.userMessage().getRole()).isEqualTo(MessageRole.USER);
        assertThat(result.userMessage().getContent()).isEqualTo("Hola modelo");
        assertThat(result.assistantMessage().getRole()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(result.assistantMessage().getContent()).isEqualTo("Hola, soy el LLM local");

        Conversation saved = repository.findById(existing.getId()).orElseThrow();
        List<Message> savedMessages = saved.getMessages();
        assertThat(savedMessages).hasSize(2);
        assertThat(saved.getLastUserMessageAt()).isEqualTo(NOW);
    }

    @Test
    void shouldThrowNotFoundWhenConversationDoesNotExist() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        LlmChatPort fakeLlm = history -> "no debería llamarse";
        SendMessageService service = new SendMessageService(repository, fakeLlm, CLOCK);

        ConversationId unknownId = ConversationId.generate();

        assertThatThrownBy(() -> service.execute(
                new SendMessageCommand(unknownId, USER_ID, "Hola")
        )).isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldHideConversationOwnedByAnotherUser() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation existing = Conversation.start(USER_ID, ConversationTitle.of("Privada"), NOW);
        repository.save(existing);
        LlmChatPort fakeLlm = history -> "no debería llamarse";
        SendMessageService service = new SendMessageService(repository, fakeLlm, CLOCK);
        UserId intruder = UserId.from("22222222-2222-2222-2222-222222222222");

        assertThatThrownBy(() -> service.execute(
                new SendMessageCommand(existing.getId(), intruder, "Hola")
        )).isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldRejectMessageWhenConversationIsClosed() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation existing = Conversation.start(USER_ID, ConversationTitle.of("Cerrada"), NOW);
        existing.addUserMessage("Hola", NOW);
        existing.close(NOW.plusSeconds(900), "Hasta pronto");
        repository.save(existing);
        LlmChatPort fakeLlm = history -> "no debería llamarse";
        SendMessageService service = new SendMessageService(repository, fakeLlm, CLOCK);

        assertThatThrownBy(() -> service.execute(
                new SendMessageCommand(existing.getId(), USER_ID, "Hola de nuevo")
        )).isInstanceOf(ConversationClosedException.class);
    }
}
