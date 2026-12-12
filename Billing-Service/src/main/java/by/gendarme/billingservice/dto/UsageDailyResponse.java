package by.gendarme.billingservice.dto;

import java.time.LocalDate;

public record UsageDailyResponse(
        LocalDate date,
        long requests,
        long promptTokens,
        long completionTokens,
        long chargedTokens
) {
}
