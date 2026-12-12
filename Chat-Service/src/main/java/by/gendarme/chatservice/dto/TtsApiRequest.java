package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TtsApiRequest(
        @NotBlank String model,
        @NotBlank @Size(max = 4096) String input,
        String voice,
        @JsonProperty("response_format") String responseFormat
) {
}
