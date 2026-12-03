package com.example.chatbotSpringBoot.conversation.infrastructure.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class InactivityPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void shouldApplyDefaultsWhenPropertiesAreMissing() {
        InactivityProperties properties = new InactivityProperties(
                null, null, null, null, null, null
        );

        assertThat(properties.nudgeAfter()).isEqualTo(Duration.ofMinutes(12));
        assertThat(properties.closeAfter()).isEqualTo(Duration.ofMinutes(15));
        assertThat(properties.checkInterval()).isEqualTo(Duration.ofSeconds(60));
        assertThat(properties.batchSize()).isEqualTo(100);
        assertThat(validator.validate(properties)).isEmpty();
    }

    @Test
    void shouldRejectNudgeAfterClose() {
        InactivityProperties properties = new InactivityProperties(
                Duration.ofMinutes(20),
                Duration.ofMinutes(15),
                Duration.ofSeconds(60),
                100,
                "¿Algo más?",
                "Hasta pronto"
        );

        assertThat(validator.validate(properties))
                .anyMatch(violation -> violation.getMessage().contains("nudge-after"));
    }

    @Test
    void shouldRejectCheckIntervalBelowTenSeconds() {
        InactivityProperties properties = new InactivityProperties(
                Duration.ofMinutes(12),
                Duration.ofMinutes(15),
                Duration.ofSeconds(5),
                100,
                "¿Algo más?",
                "Hasta pronto"
        );

        assertThat(validator.validate(properties))
                .anyMatch(violation -> violation.getMessage().contains("check-interval"));
    }
}
