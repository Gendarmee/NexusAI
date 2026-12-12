package by.gendarme.billingservice.exception;

public class InsufficientBalanceException extends RuntimeException {

    private final long required;
    private final long available;

    public InsufficientBalanceException(long required, long available) {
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
