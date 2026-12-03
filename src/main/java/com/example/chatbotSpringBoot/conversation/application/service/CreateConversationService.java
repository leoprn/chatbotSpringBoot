package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationCommand;
import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationUseCase;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConcurrentConversationModificationException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import jakarta.validation.Valid;

import java.time.Clock;
import java.util.Objects;

public class CreateConversationService implements CreateConversationUseCase {

    private final ConversationRepository conversationRepository;
    private final Clock clock;

    public CreateConversationService(ConversationRepository conversationRepository, Clock clock) {
        this.conversationRepository = Objects.requireNonNull(
                conversationRepository,
                "conversationRepository es obligatorio"
        );
        this.clock = Objects.requireNonNull(clock, "clock es obligatorio");
    }

    @Override
    public Conversation execute(@Valid CreateConversationCommand command) {
          return conversationRepository.findActiveByUserId(command.userId())
                .orElseGet(() -> createOrReturnConcurrentWinner(command));
    }

    private Conversation createOrReturnConcurrentWinner(CreateConversationCommand command) {
        try {
            return conversationRepository.save(
                    Conversation.start(
                            command.userId(),
                            ConversationTitle.of(command.title()),
                            clock.instant()
                    )
            );
        } catch (ConcurrentConversationModificationException ex) {
            // Otra petición del mismo usuario ganó la carrera del índice único (active_user_id).
            return conversationRepository.findActiveByUserId(command.userId())
                    .orElseThrow(() -> ex);
        }
    }
}
