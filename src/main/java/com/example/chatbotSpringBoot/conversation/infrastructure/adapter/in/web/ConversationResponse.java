package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(
        @Schema(description = "Identificador único de la conversación")
        UUID id,
        @Schema(description = "Identificador del usuario dueño de la conversación")
        UUID userId,
        @Schema(description = "Título de la conversación", example = "Consultas sobre Spring AI")
        String title,
        @Schema(description = "Estado actual de la conversación", example = "ACTIVE")
        ConversationStatus status,
        @Schema(description = "Fecha y hora de creación (UTC)")
        Instant createdAt,
        @Schema(description = "Fecha y hora de última actualización (UTC)")
        Instant updatedAt
) {

    public static ConversationResponse from(Conversation conversation) {
        return new ConversationResponse(
                conversation.getId().value(),
                conversation.getUserId().value(),
                conversation.getTitle().value(),
                conversation.getStatus(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt()
        );
    }
}
