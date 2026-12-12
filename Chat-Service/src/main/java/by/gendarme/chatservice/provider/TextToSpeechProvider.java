package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import reactor.core.publisher.Mono;

public interface TextToSpeechProvider {

    String provider();

    boolean available();

    Mono<TtsResult> synthesize(TtsRequest request, ModelEntity model);
}
