package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import reactor.core.publisher.Mono;

public interface ImageProvider {

    String provider();

    boolean available();

    Mono<ImageResult> generate(ImageRequest request, ModelEntity model);
}
