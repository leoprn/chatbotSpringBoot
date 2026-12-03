package com.example.chatbotSpringBoot.conversation.infrastructure.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "conversation.inactivity")
public record InactivityProperties(
        @NotNull Duration nudgeAfter,
        @NotNull Duration closeAfter,
        @NotNull Duration checkInterval,
        @Positive Integer batchSize,
        @NotBlank String nudgeMessage,
        @NotBlank String farewellMessage
) {

    public InactivityProperties {
        nudgeAfter = nudgeAfter != null ? nudgeAfter : Duration.ofMinutes(12);
        closeAfter = closeAfter != null ? closeAfter : Duration.ofMinutes(15);
        checkInterval = checkInterval != null ? checkInterval : Duration.ofSeconds(60);
        batchSize = batchSize != null ? batchSize : 100;
        nudgeMessage = nudgeMessage != null ? nudgeMessage : "Necesitas ayuda con algo más?";
        farewellMessage = farewellMessage != null ? farewellMessage : "Ha sido un placer ayudarte. Hasta pronto!";
    }

    @AssertTrue(message = "nudge-after debe ser positivo")
    public boolean isNudgeAfterPositive() {
        return nudgeAfter != null && !nudgeAfter.isNegative() && !nudgeAfter.isZero();
    }

    @AssertTrue(message = "close-after debe ser positivo")
    public boolean isCloseAfterPositive() {
        return closeAfter != null && !closeAfter.isNegative() && !closeAfter.isZero();
    }

    @AssertTrue(message = "nudge-after debe ser menor que close-after")
    public boolean isNudgeBeforeClose() {
        return nudgeAfter != null && closeAfter != null && nudgeAfter.compareTo(closeAfter) < 0;
    }

    @AssertTrue(message = "check-interval debe ser de al menos 10 segundos")
    public boolean isCheckIntervalReasonable() {
        return checkInterval != null && checkInterval.compareTo(Duration.ofSeconds(10)) >= 0;
    }
}
