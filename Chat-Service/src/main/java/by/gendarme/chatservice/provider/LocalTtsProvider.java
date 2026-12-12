package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.entity.ModelEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class LocalTtsProvider implements TextToSpeechProvider {

    private final VoiceClient voiceClient;
    private final ChatProperties properties;

    public LocalTtsProvider(VoiceClient voiceClient, ChatProperties properties) {
        this.voiceClient = voiceClient;
        this.properties = properties;
    }

    @Override
    public String provider() {
        return "LOCAL_TTS";
    }

    @Override
    public boolean available() {
        return properties.isVoiceEnabled();
    }

    @Override
    public Mono<TtsResult> synthesize(TtsRequest request, ModelEntity model) {
        String format = request.format() == null || request.format().isBlank() ? "wav" : request.format();
        return voiceClient.speak(new TtsRequest(request.input(), request.voice(), format))
                .map(bytes -> new TtsResult(bytes, "wav".equals(format) ? "audio/wav" : "audio/mpeg"));
    }
}
