package by.gendarme.chatservice.exception;

public class ModelNotFoundException extends RuntimeException {
    public ModelNotFoundException(String model) {
        super("Model not found or disabled: " + model);
    }
}
