package by.gendarme.chatservice.exception;

import java.util.LinkedHashMap;
import java.util.Map;

public final class OpenAiErrors {

    private OpenAiErrors() {
    }

    public static Map<String, Object> body(String message, String type, String code) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("message", message);
        error.put("type", type);
        error.put("param", null);
        error.put("code", code);
        return Map.of("error", error);
    }
}
