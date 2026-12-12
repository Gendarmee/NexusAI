package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.util.WavGenerator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class MockTtsProvider implements TextToSpeechProvider {

    @Override
    public String provider() {
        return "MOCK";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Mono<TtsResult> synthesize(TtsRequest request, ModelEntity model) {
        return Mono.fromSupplier(() -> new TtsResult(WavGenerator.tone(0.9), "audio/wav"))
                .delayElement(Duration.ofMillis(200));
    }
}
