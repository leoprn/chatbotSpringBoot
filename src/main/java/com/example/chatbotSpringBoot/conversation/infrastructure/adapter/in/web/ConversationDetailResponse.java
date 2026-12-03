package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConversationDetailResponse(
        @Schema(description = "Identificador único de la conversación")
        UUID id,
        @Schema(description = "Identificador del usuario dueño de la conversación")
        UUID userId,
        @Schema(description = "Título de la conversación", example = "Mi charla con Gemma")
        String title,
        @Schema(description = "Estado actual de la conversación", example = "ACTIVE")
        ConversationStatus status,
        @Schema(description = "Fecha y hora de creación (UTC)")
        Instant createdAt,
        @Schema(description = "Fecha y hora de última actualización (UTC)")
        Instant updatedAt,
        @Schema(description = "Instante del último mensaje del usuario, usado para medir inactividad")
        Instant lastUserMessageAt,
        @Schema(description = "Instante del recordatorio de inactividad en el ciclo actual")
        Instant nudgeSentAt,
        @Schema(description = "Instante de cierre de la conversación")
        Instant closedAt,
        @Schema(description = "Historial ordenado de mensajes entre el usuario y el LLM")
        List<MessageResponse> messages
) {

    public static ConversationDetailResponse from(Conversation conversation) {
        List<MessageResponse> messages = conversation.getMessages().stream()
                .map(MessageResponse::from)
                .toList();

        return new ConversationDetailResponse(
                conversation.getId().value(),
                conversation.getUserId().value(),
                conversation.getTitle().value(),
                conversation.getStatus(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt(),
                conversation.getLastUserMessageAt(),
                conversation.getNudgeSentAt(),
                conversation.getClosedAt(),
                messages
        );
    }
}
