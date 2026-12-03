package com.example.chatbotSpringBoot.conversation.domain.port.out;

import com.example.chatbotSpringBoot.conversation.domain.model.Message;

import java.util.List;

public interface LlmChatPort {

    String generateReply(List<Message> conversationHistory);
}
