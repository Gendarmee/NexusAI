package by.gendarme.chatservice.exception;

public class InsufficientQuotaException extends RuntimeException {

    private final long required;
    private final long available;

    public InsufficientQuotaException(long required, long available) {
        super("Insufficient token balance: required " + required + ", available " + available);
        this.required = required;
        this.available = available;
    }

    public long getRequired() {
        return required;
    }

    public long getAvailable() {
        return available;
    }
}
