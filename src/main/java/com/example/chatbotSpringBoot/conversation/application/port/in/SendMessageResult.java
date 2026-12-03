package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;

public record SendMessageResult(
        ConversationId conversationId,
        Message userMessage,
        Message assistantMessage
) {
}
