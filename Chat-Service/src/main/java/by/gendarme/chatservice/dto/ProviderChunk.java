package by.gendarme.chatservice.dto;

public record ProviderChunk(
        String role,
        String content,
        String finishReason,
        Long promptTokens,
        Long completionTokens
) {
    public static ProviderChunk text(String content) {
        return new ProviderChunk(null, content, null, null, null);
    }

    public static ProviderChunk finish(String reason) {
        return new ProviderChunk(null, null, reason, null, null);
    }
}
