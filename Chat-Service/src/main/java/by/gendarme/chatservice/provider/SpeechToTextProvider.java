package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import reactor.core.publisher.Mono;

public interface SpeechToTextProvider {

    String provider();

    boolean available();

    Mono<TranscriptionResult> transcribe(TranscriptionRequest request, ModelEntity model);
}
