package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageKind;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        @Schema(description = "Identificador único del mensaje")
        UUID id,
        @Schema(description = "Rol del emisor del mensaje", example = "USER")
        MessageRole role,
        @Schema(description = "Tipo de mensaje", example = "CHAT")
        MessageKind kind,
        @Schema(description = "Contenido del mensaje")
        String content,
        @Schema(description = "Fecha y hora de creación (UTC)")
        Instant createdAt
) {

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId().value(),
                message.getRole(),
                message.getKind(),
                message.getContent(),
                message.getCreatedAt()
        );
    }
}
