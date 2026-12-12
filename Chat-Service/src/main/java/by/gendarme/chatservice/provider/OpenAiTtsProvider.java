package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.entity.ModelEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@Component
public class OpenAiTtsProvider implements TextToSpeechProvider {

    private final OpenAiCompatibleClient client;
    private final ChatProperties properties;

    public OpenAiTtsProvider(OpenAiCompatibleClient client, ChatProperties properties) {
        this.client = client;
        this.properties = properties;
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
    public Mono<TtsResult> synthesize(TtsRequest request, ModelEntity model) {
        String format = request.format() == null || request.format().isBlank() ? "mp3" : request.format();
        Map<String, Object> body = new HashMap<>();
        body.put("model", model.getUpstreamModel());
        body.put("input", request.input());
        body.put("voice", request.voice() == null || request.voice().isBlank() ? "alloy" : request.voice());
        body.put("response_format", format);
        String contentType = switch (format) {
            case "wav" -> "audio/wav";
            case "opus" -> "audio/ogg";
            case "aac" -> "audio/aac";
            case "flac" -> "audio/flac";
            default -> "audio/mpeg";
        };
        return client.speech(properties.getOpenaiBaseUrl(), properties.getOpenaiApiKey(), body)
                .map(bytes -> new TtsResult(bytes, contentType));
    }
}
