package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationNotFoundException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.support.InMemoryConversationRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GetConversationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final UserId USER_ID = UserId.from("11111111-1111-1111-1111-111111111111");

    @Test
    void shouldReturnConversationWhenFoundAndOwnedByUser() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation saved = Conversation.start(USER_ID, ConversationTitle.of("Conversación guardada"), NOW);
        saved.addUserMessage("Hola", NOW);
        repository.save(saved);

        GetConversationService service = new GetConversationService(repository);

        Conversation found = service.execute(saved.getId(), USER_ID);

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getMessages()).hasSize(1);
    }

    @Test
    void shouldThrowNotFoundWhenConversationDoesNotExist() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        GetConversationService service = new GetConversationService(repository);

        ConversationId unknownId = ConversationId.generate();

        assertThatThrownBy(() -> service.execute(unknownId, USER_ID))
                .isInstanceOf(ConversationNotFoundException.class);
    }

    @Test
    void shouldHideConversationOwnedByAnotherUser() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        Conversation saved = Conversation.start(USER_ID, ConversationTitle.of("Privada"), NOW);
        repository.save(saved);
        UserId intruder = UserId.from("22222222-2222-2222-2222-222222222222");

        GetConversationService service = new GetConversationService(repository);

        assertThatThrownBy(() -> service.execute(saved.getId(), intruder))
                .isInstanceOf(ConversationNotFoundException.class);
    }
}
