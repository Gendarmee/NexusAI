package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import reactor.core.publisher.Mono;

public interface EmbeddingProvider {

    String provider();

    boolean available();

    Mono<EmbeddingResult> embed(EmbeddingRequest request, ModelEntity model);
}
