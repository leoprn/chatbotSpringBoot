package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.GetConversationUseCase;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationNotFoundException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;

import java.util.Objects;

public class GetConversationService implements GetConversationUseCase {

    private final ConversationRepository conversationRepository;

    public GetConversationService(ConversationRepository conversationRepository) {
        this.conversationRepository = Objects.requireNonNull(
                conversationRepository,
                "conversationRepository es obligatorio"
        );
    }

    @Override
    public Conversation execute(ConversationId conversationId, UserId userId) {
        Objects.requireNonNull(conversationId, "conversationId es obligatorio");
        Objects.requireNonNull(userId, "userId es obligatorio");

        return conversationRepository.findById(conversationId)
                .filter(conversation -> conversation.getUserId().equals(userId))
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }
}
