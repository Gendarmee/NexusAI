package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class SpeechToTextProviderFactory {

    private final Map<String, SpeechToTextProvider> providers = new HashMap<>();

    public SpeechToTextProviderFactory(List<SpeechToTextProvider> providerList) {
        providerList.forEach(provider -> providers.put(provider.provider().toUpperCase(Locale.ROOT), provider));
    }

    public SpeechToTextProvider get(ModelEntity model) {
        SpeechToTextProvider provider = providers.get(model.getProvider().toUpperCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderUnavailableException("Unknown STT provider: " + model.getProvider());
        }
        if (!provider.available()) {
            throw new ProviderUnavailableException(
                    "STT provider " + model.getProvider() + " is not configured");
        }
        return provider;
    }
}
