package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class TextToSpeechProviderFactory {

    private final Map<String, TextToSpeechProvider> providers = new HashMap<>();

    public TextToSpeechProviderFactory(List<TextToSpeechProvider> providerList) {
        providerList.forEach(provider -> providers.put(provider.provider().toUpperCase(Locale.ROOT), provider));
    }

    public TextToSpeechProvider get(ModelEntity model) {
        TextToSpeechProvider provider = providers.get(model.getProvider().toUpperCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderUnavailableException("Unknown TTS provider: " + model.getProvider());
        }
        if (!provider.available()) {
            throw new ProviderUnavailableException(
                    "TTS provider " + model.getProvider() + " is not configured");
        }
        return provider;
    }
}
