package by.gendarme.chatservice.dto;

public record TranscriptionResponse(
        String text,
        String language,
        Double duration,
        String model
) {
}
