package com.example.chatbotSpringBoot.conversation.domain.model;

import com.example.chatbotSpringBoot.conversation.domain.exception.InvalidConversationException;

public record ConversationTitle(String value) {

    public static final int MAX_LENGTH = 120;
    public static final String DEFAULT_TITLE = "Nueva conversación";

    public ConversationTitle {
        if (value == null || value.isBlank()) {
            value = DEFAULT_TITLE;
        } else {
            value = value.trim();
            if (value.length() > MAX_LENGTH) {
                throw new InvalidConversationException(
                        "El título no puede superar los " + MAX_LENGTH + " caracteres"
                );
            }
        }
    }

    public static ConversationTitle of(String rawTitle) {
        return new ConversationTitle(rawTitle);
    }

    public static ConversationTitle defaultTitle() {
        return new ConversationTitle(DEFAULT_TITLE);
    }
}
