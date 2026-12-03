package com.example.chatbotSpringBoot.conversation.application.service;

import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageCommand;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageResult;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageUseCase;
import com.example.chatbotSpringBoot.conversation.domain.exception.ConversationNotFoundException;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import com.example.chatbotSpringBoot.conversation.domain.port.out.LlmChatPort;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public class SendMessageService implements SendMessageUseCase {

    private final ConversationRepository conversationRepository;
    private final LlmChatPort llmChatPort;
    private final Clock clock;

    public SendMessageService(
            ConversationRepository conversationRepository,
            LlmChatPort llmChatPort,
            Clock clock
    ) {
        this.conversationRepository = Objects.requireNonNull(
                conversationRepository,
                "conversationRepository es obligatorio"
        );
        this.llmChatPort = Objects.requireNonNull(
                llmChatPort,
                "llmChatPort es obligatorio"
        );
        this.clock = Objects.requireNonNull(clock, "clock es obligatorio");
    }

    @Override
    public SendMessageResult execute(SendMessageCommand command) {
        Objects.requireNonNull(command, "command es obligatorio");

        Conversation conversation = conversationRepository.findById(command.conversationId())
                .filter(found -> found.getUserId().equals(command.userId()))
                .orElseThrow(() -> new ConversationNotFoundException(command.conversationId()));

        Instant now = clock.instant();
        Message userMessage = conversation.addUserMessage(command.content(), now);

        String assistantReply = llmChatPort.generateReply(conversation.getMessages());
        Message assistantMessage = conversation.addAssistantMessage(assistantReply, clock.instant());

        conversationRepository.save(conversation);

        return new SendMessageResult(
                conversation.getId(),
                userMessage,
                assistantMessage
        );
    }
}
