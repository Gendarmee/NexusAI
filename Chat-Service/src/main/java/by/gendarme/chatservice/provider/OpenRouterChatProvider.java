package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.service.TokenEstimator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class OpenRouterChatProvider extends AbstractOpenAiChatProvider {

    public OpenRouterChatProvider(OpenAiCompatibleClient client,
                                  ChatProperties properties,
                                  ObjectMapper objectMapper,
                                  TokenEstimator tokenEstimator) {
        super(client, properties, objectMapper, tokenEstimator);
    }

    @Override
    public String provider() {
        return "OPENROUTER";
    }

    @Override
    public boolean available() {
        return properties.isOpenrouterEnabled()
                && properties.getOpenrouterApiKey() != null
                && !properties.getOpenrouterApiKey().isBlank();
    }

    @Override
    protected String baseUrl() {
        return properties.getOpenrouterBaseUrl();
    }

    @Override
    protected String apiKey() {
        return properties.getOpenrouterApiKey();
    }

    @Override
    protected Map<String, String> extraHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("HTTP-Referer", properties.getOpenrouterReferer());
        headers.put("X-Title", properties.getOpenrouterTitle());
        return headers;
    }

    @Override
    protected boolean includeUsage() {
        return true;
    }
}
