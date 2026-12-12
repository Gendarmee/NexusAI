package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ImageResponse(
        long created,
        List<ImageData> data
) {
    public record ImageData(
            @JsonProperty("b64_json") String b64Json,
            String url,
            @JsonProperty("revised_prompt") String revisedPrompt
    ) {
    }
}
