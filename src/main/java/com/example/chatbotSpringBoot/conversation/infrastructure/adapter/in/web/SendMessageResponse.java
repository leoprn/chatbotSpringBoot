package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record SendMessageResponse(
        @Schema(description = "Identificador de la conversación")
        UUID conversationId,
        @Schema(description = "Mensaje enviado por el usuario")
        MessageResponse userMessage,
        @Schema(description = "Respuesta generada por el LLM")
        MessageResponse assistantMessage
) {

    public static SendMessageResponse from(SendMessageResult result) {
        return new SendMessageResponse(
                result.conversationId().value(),
                MessageResponse.from(result.userMessage()),
                MessageResponse.from(result.assistantMessage())
        );
    }
}
