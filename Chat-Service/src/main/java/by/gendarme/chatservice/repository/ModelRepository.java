package by.gendarme.chatservice.repository;

import by.gendarme.chatservice.entity.ModelEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ModelRepository extends ReactiveCrudRepository<ModelEntity, String> {

    Flux<ModelEntity> findByEnabledTrueOrderBySortOrderAsc();

    Flux<ModelEntity> findAllByOrderBySortOrderAsc();

    Mono<ModelEntity> findByIdAndEnabledTrue(String id);
}
