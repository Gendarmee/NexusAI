package by.gendarme.chatservice.repository;

import by.gendarme.chatservice.entity.MessageEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface MessageRepository extends ReactiveCrudRepository<MessageEntity, UUID> {

    Flux<MessageEntity> findByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    Mono<Void> deleteByConversationId(UUID conversationId);
}
