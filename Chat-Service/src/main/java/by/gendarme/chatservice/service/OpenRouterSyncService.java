package by.gendarme.chatservice.service;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.dto.SyncModelsResponse;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderException;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import by.gendarme.chatservice.repository.ModelRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
public class OpenRouterSyncService {

    private final WebClient webClient;
    private final ChatProperties properties;
    private final ModelRepository modelRepository;
    private final R2dbcEntityTemplate entityTemplate;
    private final ObjectMapper objectMapper;

    public OpenRouterSyncService(WebClient.Builder builder,
                                 ChatProperties properties,
                                 ModelRepository modelRepository,
                                 R2dbcEntityTemplate entityTemplate,
                                 ObjectMapper objectMapper) {
        this.webClient = builder.baseUrl(properties.getOpenrouterBaseUrl()).build();
        this.properties = properties;
        this.modelRepository = modelRepository;
        this.entityTemplate = entityTemplate;
        this.objectMapper = objectMapper;
    }

    public Mono<SyncModelsResponse> sync() {
        if (!properties.isOpenrouterEnabled()
                || properties.getOpenrouterApiKey() == null
                || properties.getOpenrouterApiKey().isBlank()) {
            return Mono.error(new ProviderUnavailableException(
                    "OpenRouter is not configured. Set OPENROUTER_ENABLED=true and OPENROUTER_API_KEY."));
        }
        return webClient.get()
                .uri("/models")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getOpenrouterApiKey())
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .map(body -> new ProviderException("OpenRouter models request failed: " + body)))
                .bodyToMono(String.class)
                .map(this::parseModels)
                .flatMap(models -> Flux.fromIterable(models)
                        .concatMap(model -> modelRepository.existsById(model.getId())
                                .flatMap(exists -> exists
                                        ? modelRepository.save(model)
                                        : entityTemplate.insert(ModelEntity.class).using(model)))
                        .count()
                        .then(modelRepository.count())
                        .map(total -> new SyncModelsResponse(models.size(), total.intValue())));
    }

    private List<ModelEntity> parseModels(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            List<ModelEntity> models = new ArrayList<>();
            int index = 0;
            for (JsonNode item : root.path("data")) {
                if (index >= 100) {
                    break;
                }
                String upstreamId = item.path("id").asString("");
                if (upstreamId.isBlank()) {
                    continue;
                }
                JsonNode pricing = item.path("pricing");
                double promptPrice = parseDouble(pricing.path("prompt"));
                double completionPrice = parseDouble(pricing.path("completion"));
                boolean free = promptPrice <= 0 && completionPrice <= 0;
                boolean vision = false;
                for (JsonNode modality : item.path("architecture").path("input_modalities")) {
                    if ("image".equalsIgnoreCase(modality.asString(""))) {
                        vision = true;
                    }
                }
                String id = "openrouter/" + upstreamId;
                ModelEntity entity = ModelEntity.builder()
                        .id(id)
                        .name(item.path("name").asString(upstreamId))
                        .description(item.path("description").asString(""))
                        .provider("OPENROUTER")
                        .upstreamModel(upstreamId)
                        .capabilities(vision ? "CHAT,VISION" : "CHAT")
                        .contextLength(item.path("context_length").asInt(0))
                        .multiplier(Math.max(1.0, Math.ceil(promptPrice * 1_000_000 * 10)))
                        .free(free)
                        .enabled(true)
                        .inputPricePerMillion(promptPrice * 1_000_000)
                        .outputPricePerMillion(completionPrice * 1_000_000)
                        .sortOrder(1000 + index)
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();
                models.add(entity);
                index++;
            }
            log.info("Parsed {} OpenRouter models", models.size());
            return models;
        } catch (Exception ex) {
            throw new ProviderException("Cannot parse OpenRouter models", ex);
        }
    }

    private double parseDouble(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return 0;
        }
        try {
            return Double.parseDouble(node.asString("0"));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
