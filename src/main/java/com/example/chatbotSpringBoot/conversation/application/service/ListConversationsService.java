package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.ListConversationsUseCase;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;

import java.util.List;
import java.util.Objects;

public class ListConversationsService implements ListConversationsUseCase {

    private final ConversationRepository conversationRepository;

    public ListConversationsService(ConversationRepository conversationRepository) {
        this.conversationRepository = Objects.requireNonNull(
                conversationRepository,
                "conversationRepository es obligatorio"
        );
    }

    @Override
    public List<Conversation> execute(UserId userId) {
        Objects.requireNonNull(userId, "userId es obligatorio");
        return conversationRepository.findByUserId(userId);
    }
}
