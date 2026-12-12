package by.gendarme.billingservice.repository;

public interface UsageTotals {
    long getRequests();

    long getPromptTokens();

    long getCompletionTokens();

    long getChargedTokens();
}
