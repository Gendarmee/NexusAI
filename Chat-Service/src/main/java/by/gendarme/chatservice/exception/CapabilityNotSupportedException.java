package by.gendarme.chatservice.exception;

public class CapabilityNotSupportedException extends RuntimeException {
    public CapabilityNotSupportedException(String model, String capability) {
        super("Model " + model + " does not support capability " + capability);
    }
}
