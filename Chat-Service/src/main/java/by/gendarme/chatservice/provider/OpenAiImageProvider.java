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
public class OpenAiImageProvider implements ImageProvider {

    private final OpenAiCompatibleClient client;
    private final ChatProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiImageProvider(OpenAiCompatibleClient client,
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
    public Mono<ImageResult> generate(ImageRequest request, ModelEntity model) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model.getUpstreamModel());
        body.put("prompt", request.prompt());
        body.put("n", Math.max(1, Math.min(request.n(), 4)));
        if (request.size() != null && !request.size().isBlank()) {
            body.put("size", request.size());
        }
        body.put("response_format", "b64_json");
        return client.images(properties.getOpenaiBaseUrl(), properties.getOpenaiApiKey(), body)
                .map(response -> {
                    try {
                        JsonNode root = objectMapper.readTree(response);
                        List<String> images = new ArrayList<>();
                        for (JsonNode item : root.path("data")) {
                            String b64 = item.path("b64_json").asString(null);
                            if (b64 != null) {
                                images.add(b64);
                            }
                        }
                        return new ImageResult(images);
                    } catch (Exception ex) {
                        throw new ProviderException("Cannot parse image response", ex);
                    }
                });
    }
}
