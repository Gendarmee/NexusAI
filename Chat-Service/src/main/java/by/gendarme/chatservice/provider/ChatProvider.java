package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.dto.ProviderChatRequest;
import by.gendarme.chatservice.dto.ProviderChatResult;
import by.gendarme.chatservice.dto.ProviderChunk;
import by.gendarme.chatservice.entity.ModelEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ChatProvider {

    String provider();

    boolean available();

    Flux<ProviderChunk> stream(ProviderChatRequest request, ModelEntity model);

    Mono<ProviderChatResult> complete(ProviderChatRequest request, ModelEntity model);
}
