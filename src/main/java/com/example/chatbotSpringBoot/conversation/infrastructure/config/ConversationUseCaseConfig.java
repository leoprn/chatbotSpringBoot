package com.example.chatbotSpringBoot.conversation.infrastructure.config;

import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.GetConversationUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.ListConversationsUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.ProcessInactivityUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageUseCase;
import com.example.chatbotSpringBoot.conversation.application.service.CreateConversationService;
import com.example.chatbotSpringBoot.conversation.application.service.GetConversationService;
import com.example.chatbotSpringBoot.conversation.application.service.ListConversationsService;
import com.example.chatbotSpringBoot.conversation.application.service.ProcessInactivityService;
import com.example.chatbotSpringBoot.conversation.application.service.SendMessageService;
import com.example.chatbotSpringBoot.conversation.domain.policy.InactivityPolicy;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import com.example.chatbotSpringBoot.conversation.domain.port.out.LlmChatPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(InactivityProperties.class)
public class ConversationUseCaseConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public CreateConversationUseCase createConversationUseCase(
            ConversationRepository conversationRepository,
            Clock clock
    ) {
        return new CreateConversationService(conversationRepository, clock);
    }

    @Bean
    public SendMessageUseCase sendMessageUseCase(
            ConversationRepository conversationRepository,
            LlmChatPort llmChatPort,
            Clock clock
    ) {
        return new SendMessageService(conversationRepository, llmChatPort, clock);
    }

    @Bean
    public GetConversationUseCase getConversationUseCase(
            ConversationRepository conversationRepository
    ) {
        return new GetConversationService(conversationRepository);
    }

    @Bean
    public ListConversationsUseCase listConversationsUseCase(
            ConversationRepository conversationRepository
    ) {
        return new ListConversationsService(conversationRepository);
    }

    @Bean
    public InactivityPolicy inactivityPolicy(InactivityProperties properties) {
        return new InactivityPolicy(properties.nudgeAfter(), properties.closeAfter());
    }

    @Bean
    public ProcessInactivityUseCase processInactivityUseCase(
            ConversationRepository conversationRepository,
            InactivityPolicy inactivityPolicy,
            InactivityProperties properties,
            Clock clock
    ) {
        return new ProcessInactivityService(
                conversationRepository,
                inactivityPolicy,
                properties.nudgeMessage(),
                properties.farewellMessage(),
                properties.batchSize(),
                clock
        );
    }
}
