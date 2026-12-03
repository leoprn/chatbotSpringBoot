package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.ai;

import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.port.out.LlmChatPort;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class SpringAiChatAdapter implements LlmChatPort {

    private static final String DEFAULT_SYSTEM_PROMPT =
            "Eres un asistente útil, claro y conciso. Responde en español salvo que el usuario te hable en otro idioma.";

    private final ChatClient chatClient;

    SpringAiChatAdapter(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @Override
    public String generateReply(List<Message> conversationHistory) {
        List<org.springframework.ai.chat.messages.Message> promptMessages = conversationHistory.stream()
                .map(this::toSpringAiMessage)
                .toList();

        String reply = chatClient.prompt()
                .system(DEFAULT_SYSTEM_PROMPT)
                .messages(promptMessages)
                .call()
                .content();

        if (reply == null || reply.isBlank()) {
            throw new IllegalStateException("El modelo LLM devolvió una respuesta vacía");
        }
        return reply;
    }

    private org.springframework.ai.chat.messages.Message toSpringAiMessage(Message message) {
        return switch (message.getRole()) {
            case USER -> new UserMessage(message.getContent());
            case ASSISTANT -> new AssistantMessage(message.getContent());
            case SYSTEM -> new SystemMessage(message.getContent());
        };
    }
}
