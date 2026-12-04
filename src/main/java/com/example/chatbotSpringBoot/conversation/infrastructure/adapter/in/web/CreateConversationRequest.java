package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @Schema(
                description = "Título opcional de la conversación. Si se omite o está vacío, se asigna 'Nueva conversación'.",
                example = "Consultas sobre Spring AI",
                maxLength = ConversationTitle.MAX_LENGTH
        )
        @Size(
                max = ConversationTitle.MAX_LENGTH,
                message = "El título no puede superar los " + ConversationTitle.MAX_LENGTH + " caracteres"
        )
        String title
) {
}
