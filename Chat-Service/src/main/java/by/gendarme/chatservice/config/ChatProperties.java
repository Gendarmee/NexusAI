package by.gendarme.chatservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "nexus.chat")
public class ChatProperties {

    private String billingServiceUrl = "http://localhost:8083";

    private boolean openrouterEnabled = false;
    private String openrouterApiKey = "";
    private String openrouterBaseUrl = "https://openrouter.ai/api/v1";
    private String openrouterReferer = "http://localhost";
    private String openrouterTitle = "NexusAI";

    private boolean openaiEnabled = false;
    private String openaiApiKey = "";
    private String openaiBaseUrl = "https://api.openai.com/v1";

    private boolean ollamaEnabled = false;
    private String ollamaBaseUrl = "http://ollama:11434/v1";

    private boolean voiceEnabled = false;
    private String voiceServiceUrl = "http://voice-service:8000";

    private int defaultMaxTokens = 1024;
    private int maxMessages = 100;
    private long maxAudioBytes = 26_214_400L;
    private int maxConcurrentPerUser = 4;
    private int requestTimeoutSeconds = 180;
}
