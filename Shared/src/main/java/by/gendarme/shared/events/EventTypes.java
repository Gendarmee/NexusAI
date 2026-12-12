package by.gendarme.shared.events;

public final class EventTypes {
    public static final String USER_CREATED = "user.created";
    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String TOKENS_GRANTED = "tokens.granted";
    public static final String TOKENS_CHARGED = "tokens.charged";

    private EventTypes() {
    }
}
