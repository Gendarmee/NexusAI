package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class LocalSttProvider implements SpeechToTextProvider {

    private final VoiceClient voiceClient;
    private final ChatProperties properties;
    private final ObjectMapper objectMapper;

    public LocalSttProvider(VoiceClient voiceClient, ChatProperties properties, ObjectMapper objectMapper) {
        this.voiceClient = voiceClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String provider() {
        return "LOCAL_WHISPER";
    }

    @Override
    public boolean available() {
        return properties.isVoiceEnabled();
    }

    @Override
    public Mono<TranscriptionResult> transcribe(TranscriptionRequest request, ModelEntity model) {
        return voiceClient.transcribe(request).map(body -> {
            try {
                JsonNode root = objectMapper.readTree(body);
                return new TranscriptionResult(
                        root.path("text").asString(""),
                        root.path("language").isMissingNode() ? request.language()
                                : root.path("language").asString(request.language()),
                        root.path("duration").isMissingNode() ? null : root.path("duration").asDouble()
                );
            } catch (Exception ex) {
                throw new ProviderException("Cannot parse local transcription response", ex);
            }
        });
    }
}
