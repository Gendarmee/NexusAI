package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.repository.UsageTotals;

import java.time.Instant;

public record UsageSummaryResponse(
        long requests,
        long promptTokens,
        long completionTokens,
        long chargedTokens,
        Instant from,
        Instant to
) {
    public static UsageSummaryResponse from(UsageTotals totals, Instant from, Instant to) {
        return new UsageSummaryResponse(
                totals.getRequests(),
                totals.getPromptTokens(),
                totals.getCompletionTokens(),
                totals.getChargedTokens(),
                from,
                to
        );
    }
}
