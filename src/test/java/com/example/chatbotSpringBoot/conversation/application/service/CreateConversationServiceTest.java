package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationCommand;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.support.InMemoryConversationRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CreateConversationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UserId USER_ID = UserId.from("11111111-1111-1111-1111-111111111111");

    @Test
    void shouldCreateAndPersistConversation() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        CreateConversationService service = new CreateConversationService(repository, CLOCK);

        Conversation created = service.execute(
                new CreateConversationCommand(USER_ID, "  Consultas Java  ")
        );

        assertThat(created.getTitle().value()).isEqualTo("Consultas Java");
        assertThat(created.getUserId()).isEqualTo(USER_ID);
        assertThat(created.getStatus()).isEqualTo(ConversationStatus.ACTIVE);
        assertThat(created.getCreatedAt()).isEqualTo(NOW);
        assertThat(repository.findById(created.getId())).isPresent();
    }

    @Test
    void shouldReturnExistingActiveConversationForSameUser() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        CreateConversationService service = new CreateConversationService(repository, CLOCK);

        Conversation first = service.execute(new CreateConversationCommand(USER_ID, "Primera"));
        Conversation second = service.execute(new CreateConversationCommand(USER_ID, "Segunda"));

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getTitle().value()).isEqualTo("Primera");
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void shouldCreateSeparateConversationsForDifferentUsers() {
        InMemoryConversationRepository repository = new InMemoryConversationRepository();
        CreateConversationService service = new CreateConversationService(repository, CLOCK);
        UserId otherUser = UserId.from("22222222-2222-2222-2222-222222222222");

        Conversation first = service.execute(new CreateConversationCommand(USER_ID, "Mía"));
        Conversation second = service.execute(new CreateConversationCommand(otherUser, "Ajena"));

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(repository.findAll()).hasSize(2);
    }

    @Test
    void shouldReturnConcurrentWinnerWhenInsertLosesTheUniqueConstraintRace() {
        Conversation winner = Conversation.start(USER_ID, ConversationTitle.of("Ganadora"), NOW);
        RaceRepository repository = new RaceRepository(winner);
        CreateConversationService service = new CreateConversationService(repository, CLOCK);

        Conversation result = service.execute(new CreateConversationCommand(USER_ID, "Perdedora"));

        assertThat(result.getId()).isEqualTo(winner.getId());
        assertThat(repository.saveAttempts).isEqualTo(1);
    }

    private static class RaceRepository extends InMemoryConversationRepository {
        private final Conversation winner;
        private int findCalls;
        private int saveAttempts;

        private RaceRepository(Conversation winner) {
            this.winner = winner;
        }

        @Override
        public Optional<Conversation> findActiveByUserId(UserId userId) {
            findCalls++;
            return findCalls == 1 ? Optional.empty() : Optional.of(winner);
        }

        @Override
        public Conversation save(Conversation conversation) {
            saveAttempts++;
            throw new ConcurrentConversationModificationException();
        }
    }
}
