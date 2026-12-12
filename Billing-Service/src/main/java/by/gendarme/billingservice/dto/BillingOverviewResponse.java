package by.gendarme.billingservice.dto;

public record BillingOverviewResponse(
        BalanceResponse balance,
        SubscriptionResponse subscription,
        PlanResponse plan,
        UsageSummaryResponse usage
) {
}
