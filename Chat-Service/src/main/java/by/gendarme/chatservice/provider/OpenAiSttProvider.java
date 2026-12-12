package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class OpenAiSttProvider implements SpeechToTextProvider {

    private final OpenAiCompatibleClient client;
    private final ChatProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiSttProvider(OpenAiCompatibleClient client,
                             ChatProperties properties,
                             ObjectMapper objectMapper) {
        this.client = client;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String provider() {
        return "OPENAI";
    }

    @Override
    public boolean available() {
        return properties.isOpenaiEnabled()
                && properties.getOpenaiApiKey() != null
                && !properties.getOpenaiApiKey().isBlank();
    }

    @Override
    public Mono<TranscriptionResult> transcribe(TranscriptionRequest request, ModelEntity model) {
        TranscriptionRequest upstream = new TranscriptionRequest(
                request.audio(), request.filename(), request.contentType(),
                request.language(), request.prompt(), model.getUpstreamModel());
        return client.transcribe(properties.getOpenaiBaseUrl(), properties.getOpenaiApiKey(), upstream)
                .map(body -> {
                    try {
                        JsonNode root = objectMapper.readTree(body);
                        return new TranscriptionResult(
                                root.path("text").asString(""),
                                root.path("language").isMissingNode() ? request.language()
                                        : root.path("language").asString(request.language()),
                                root.path("duration").isMissingNode() ? null
                                        : root.path("duration").asDouble()
                        );
                    } catch (Exception ex) {
                        throw new ProviderException("Cannot parse transcription response", ex);
                    }
                });
    }
}
