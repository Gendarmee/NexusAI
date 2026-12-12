package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiEmbeddingProvider implements EmbeddingProvider {

    private final OpenAiCompatibleClient client;
    private final ChatProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiEmbeddingProvider(OpenAiCompatibleClient client,
                                   ChatProperties properties,
                                   ObjectMapper objectMapper) {
        this.client = client;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String provider() {
        return "OPENAI";
    }

    @Override
    public boolean available() {
        return properties.isOpenaiEnabled()
                && properties.getOpenaiApiKey() != null
                && !properties.getOpenaiApiKey().isBlank();
    }

    @Override
    public Mono<EmbeddingResult> embed(EmbeddingRequest request, ModelEntity model) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model.getUpstreamModel());
        body.put("input", request.input());
        body.put("encoding_format", "float");
        return client.embeddings(properties.getOpenaiBaseUrl(), properties.getOpenaiApiKey(), body)
                .map(response -> {
                    try {
                        JsonNode root = objectMapper.readTree(response);
                        List<List<Double>> embeddings = new ArrayList<>();
                        for (JsonNode item : root.path("data")) {
                            List<Double> vector = new ArrayList<>();
                            for (JsonNode value : item.path("embedding")) {
                                vector.add(value.asDouble());
                            }
                            embeddings.add(vector);
                        }
                        long promptTokens = root.path("usage").path("prompt_tokens").asLong(0);
                        return new EmbeddingResult(embeddings, promptTokens);
                    } catch (Exception ex) {
                        throw new ProviderException("Cannot parse embeddings response", ex);
                    }
                });
    }
}
