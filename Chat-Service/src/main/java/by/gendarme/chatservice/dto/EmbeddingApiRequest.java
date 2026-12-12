package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EmbeddingApiRequest(
        @NotBlank String model,
        @NotNull Object input,
        @JsonProperty("encoding_format") String encodingFormat
) {
}
