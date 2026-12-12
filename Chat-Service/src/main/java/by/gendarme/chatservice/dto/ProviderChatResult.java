package by.gendarme.chatservice.dto;

public record ProviderChatResult(
        String content,
        long promptTokens,
        long completionTokens,
        String finishReason,
        String rawResponse
) {
}
