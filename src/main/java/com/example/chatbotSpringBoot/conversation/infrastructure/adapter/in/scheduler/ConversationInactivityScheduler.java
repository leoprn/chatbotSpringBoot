package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.scheduler;

import com.example.chatbotSpringBoot.conversation.application.port.in.InactivityReport;
import com.example.chatbotSpringBoot.conversation.application.port.in.ProcessInactivityUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Adaptador de entrada programado. El dominio no conoce este reloj.
 */
@Component
@ConditionalOnProperty(
        name = "conversation.inactivity.scheduling.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class ConversationInactivityScheduler {

    private static final Logger log = LoggerFactory.getLogger(ConversationInactivityScheduler.class);

    private final ProcessInactivityUseCase processInactivityUseCase;

    public ConversationInactivityScheduler(ProcessInactivityUseCase processInactivityUseCase) {
        this.processInactivityUseCase = processInactivityUseCase;
    }

    @Scheduled(fixedDelayString = "${conversation.inactivity.check-interval:60s}")
    public void run() {
        InactivityReport report = processInactivityUseCase.execute();
        if (report.nudged() > 0 || report.closed() > 0 || report.conflicts() > 0) {
            log.info(
                    "Inactividad procesada: nudged={}, closed={}, conflicts={}",
                    report.nudged(),
                    report.closed(),
                    report.conflicts()
            );
        }
    }
}
