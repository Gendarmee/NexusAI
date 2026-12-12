package by.gendarme.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ImageApiRequest(
        @NotBlank String model,
        @NotBlank @Size(max = 4000) String prompt,
        @Min(1) @Max(4) Integer n,
        String size,
        @JsonProperty("response_format") String responseFormat
) {
}
