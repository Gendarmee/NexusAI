package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class MockSttProvider implements SpeechToTextProvider {

    @Override
    public String provider() {
        return "MOCK";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Mono<TranscriptionResult> transcribe(TranscriptionRequest request, ModelEntity model) {
        boolean russian = "ru".equalsIgnoreCase(request.language());
        String text = russian
                ? "Это демонстрационная расшифровка. Запустите профиль voice или укажите OPENAI_API_KEY, чтобы включить настоящее распознавание речи."
                : "This is a mock transcription. Start the voice profile or set OPENAI_API_KEY to enable real speech recognition.";
        return Mono.just(new TranscriptionResult(text, request.language() == null ? "en" : request.language(), 1.5))
                .delayElement(Duration.ofMillis(250));
    }
}
