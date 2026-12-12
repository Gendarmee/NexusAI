package by.gendarme.chatservice.dto;

import java.util.List;

public record ProviderChatRequest(
        String model,
        List<ChatMessageDto> messages,
        Double temperature,
        Double topP,
        Integer maxTokens,
        List<String> stop,
        boolean stream
) {
}
