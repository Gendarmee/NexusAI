package by.gendarme.chatservice.service;

import by.gendarme.chatservice.dto.AdminModelRequest;
import by.gendarme.chatservice.dto.ModelView;
import by.gendarme.chatservice.entity.Capability;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.CapabilityNotSupportedException;
import by.gendarme.chatservice.exception.ModelNotFoundException;
import by.gendarme.chatservice.repository.ModelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ModelCatalogService {

    private final ModelRepository modelRepository;
    private final R2dbcEntityTemplate entityTemplate;

    public Flux<ModelView> listEnabled() {
        return modelRepository.findByEnabledTrueOrderBySortOrderAsc().map(ModelView::from);
    }

    public Flux<ModelView> listAll() {
        return modelRepository.findAllByOrderBySortOrderAsc().map(ModelView::from);
    }

    public Mono<ModelEntity> require(String id, Capability capability) {
        return modelRepository.findByIdAndEnabledTrue(id)
                .switchIfEmpty(Mono.error(new ModelNotFoundException(id)))
                .flatMap(model -> {
                    if (!model.supports(capability)) {
                        return Mono.error(new CapabilityNotSupportedException(id, capability.name()));
                    }
                    return Mono.just(model);
                });
    }

    public Mono<ModelEntity> requireEnabled(String id) {
        return modelRepository.findByIdAndEnabledTrue(id)
                .switchIfEmpty(Mono.error(new ModelNotFoundException(id)));
    }

    public Mono<ModelEntity> create(AdminModelRequest request) {
        return modelRepository.existsById(request.id())
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(new IllegalArgumentException("Model already exists: " + request.id()));
                    }
                    return entityTemplate.insert(ModelEntity.class)
                            .using(fromRequest(request, null));
                });
    }

    public Mono<ModelEntity> update(String id, AdminModelRequest request) {
        return modelRepository.findById(id)
                .switchIfEmpty(Mono.error(new ModelNotFoundException(id)))
                .flatMap(existing -> modelRepository.save(fromRequest(request, existing)));
    }

    public Mono<Void> delete(String id) {
        return modelRepository.deleteById(id);
    }

    public Mono<Long> countEnabled() {
        return modelRepository.findByEnabledTrueOrderBySortOrderAsc().count();
    }

    private ModelEntity fromRequest(AdminModelRequest request, ModelEntity existing) {
        ModelEntity entity = existing == null
                ? ModelEntity.builder().id(request.id()).createdAt(Instant.now()).build()
                : existing;
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setProvider(request.provider().toUpperCase(Locale.ROOT));
        entity.setUpstreamModel(request.upstreamModel());
        entity.setCapabilities(request.capabilities() == null
                ? "CHAT"
                : String.join(",", request.capabilities().stream()
                        .map(value -> value.toUpperCase(Locale.ROOT))
                        .toList()));
        entity.setContextLength(request.contextLength());
        entity.setMultiplier(request.multiplier());
        entity.setFree(request.free());
        entity.setEnabled(request.enabled());
        entity.setInputPricePerMillion(request.inputPricePerMillion());
        entity.setOutputPricePerMillion(request.outputPricePerMillion());
        entity.setSortOrder(request.sortOrder());
        entity.setUpdatedAt(Instant.now());
        return entity;
    }
}
