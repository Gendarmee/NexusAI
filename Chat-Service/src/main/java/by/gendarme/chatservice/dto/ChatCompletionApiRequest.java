package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatCompletionApiRequest(
        @NotBlank(message = "model is required")
        String model,

        @NotEmpty(message = "messages must not be empty")
        @Size(max = 100, message = "too many messages")
        List<ChatMessageDto> messages,

        Double temperature,

        @JsonProperty("top_p")
        Double topP,

        @JsonProperty("max_tokens")
        @Min(1)
        @Max(32768)
        Integer maxTokens,

        Boolean stream,

        List<String> stop,

        @JsonProperty("conversation_id")
        UUID conversationId,

        Map<String, Object> metadata
) {
    public boolean streamEnabled() {
        return Boolean.TRUE.equals(stream);
    }
}
