package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.service.TokenEstimator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class OpenAiChatProvider extends AbstractOpenAiChatProvider {

    public OpenAiChatProvider(OpenAiCompatibleClient client,
                              ChatProperties properties,
                              ObjectMapper objectMapper,
                              TokenEstimator tokenEstimator) {
        super(client, properties, objectMapper, tokenEstimator);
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
    protected String baseUrl() {
        return properties.getOpenaiBaseUrl();
    }

    @Override
    protected String apiKey() {
        return properties.getOpenaiApiKey();
    }

    @Override
    protected Map<String, String> extraHeaders() {
        return Map.of();
    }

    @Override
    protected boolean includeUsage() {
        return true;
    }
}
