package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Objects;

public record CreateConversationCommand(
        @NotBlank(message = "userId es obligatorio")
        UserId userId,
        @Size(max = 30, message = "El título no puede superar los 30 caracteres")
        String title) {}
