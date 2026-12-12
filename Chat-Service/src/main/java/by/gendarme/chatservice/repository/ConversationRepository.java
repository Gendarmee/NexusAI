package by.gendarme.chatservice.repository;

import by.gendarme.chatservice.entity.ConversationEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface ConversationRepository extends ReactiveCrudRepository<ConversationEntity, UUID> {

    Flux<ConversationEntity> findByUserIdAndArchivedFalseOrderByUpdatedAtDesc(UUID userId);

    Mono<ConversationEntity> findByIdAndUserId(UUID id, UUID userId);
}
