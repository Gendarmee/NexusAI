package by.gendarme.chatservice.provider;

public record TranscriptionRequest(
        byte[] audio,
        String filename,
        String contentType,
        String language,
        String prompt,
        String model
) {
}
