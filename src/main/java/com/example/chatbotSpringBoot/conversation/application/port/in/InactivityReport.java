package com.example.chatbotSpringBoot.conversation.application.port.in;

public record InactivityReport(int nudged, int closed, int conflicts) {
}
