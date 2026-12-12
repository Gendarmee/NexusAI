package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.service.TokenEstimator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class OllamaChatProvider extends AbstractOpenAiChatProvider {

    public OllamaChatProvider(OpenAiCompatibleClient client,
                              ChatProperties properties,
                              ObjectMapper objectMapper,
                              TokenEstimator tokenEstimator) {
        super(client, properties, objectMapper, tokenEstimator);
    }

    @Override
    public String provider() {
        return "OLLAMA";
    }

    @Override
    public boolean available() {
        return properties.isOllamaEnabled();
    }

    @Override
    protected String baseUrl() {
        return properties.getOllamaBaseUrl();
    }

    @Override
    protected String apiKey() {
        return "";
    }

    @Override
    protected Map<String, String> extraHeaders() {
        return Map.of();
    }

    @Override
    protected boolean includeUsage() {
        return false;
    }
}
