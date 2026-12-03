package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SendMessageRequest(
        @Schema(
                description = "Contenido del mensaje que envía el usuario al chatbot",
                example = "Hola, ¿qué es Domain-Driven Design?"
        )
        @NotBlank(message = "El contenido del mensaje no puede estar vacío")
        String content
) {
}
