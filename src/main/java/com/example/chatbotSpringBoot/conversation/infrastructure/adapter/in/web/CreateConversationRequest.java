package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @Schema(
                description = "Título opcional de la conversación. Si se omite o está vacío, se asigna 'Nueva conversación'.",
                example = "Consultas sobre Spring AI",
                maxLength = 30
        )
        @Size(max = 30, message = "El título no puede superar los 30 caracteres")
        String title
) {
}
