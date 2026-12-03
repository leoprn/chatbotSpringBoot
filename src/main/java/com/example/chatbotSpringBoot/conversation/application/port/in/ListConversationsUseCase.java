package com.example.chatbotSpringBoot.conversation.application.port.in;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;

import java.util.List;

public interface ListConversationsUseCase {

    List<Conversation> execute(UserId userId);
}
