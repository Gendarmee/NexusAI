package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record EmbeddingResponse(
        String object,
        List<EmbeddingData> data,
        String model,
        Usage usage
) {
    public record EmbeddingData(
            String object,
            int index,
            List<Double> embedding
    ) {
    }

    public record Usage(
            @JsonProperty("prompt_tokens") long promptTokens,
            @JsonProperty("total_tokens") long totalTokens
    ) {
    }
}
