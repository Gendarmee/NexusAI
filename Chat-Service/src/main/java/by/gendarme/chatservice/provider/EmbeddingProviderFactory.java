package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class EmbeddingProviderFactory {

    private final Map<String, EmbeddingProvider> providers = new HashMap<>();

    public EmbeddingProviderFactory(List<EmbeddingProvider> providerList) {
        providerList.forEach(provider -> providers.put(provider.provider().toUpperCase(Locale.ROOT), provider));
    }

    public EmbeddingProvider get(ModelEntity model) {
        EmbeddingProvider provider = providers.get(model.getProvider().toUpperCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderUnavailableException("Unknown embedding provider: " + model.getProvider());
        }
        if (!provider.available()) {
            throw new ProviderUnavailableException(
                    "Embedding provider " + model.getProvider() + " is not configured");
        }
        return provider;
    }
}
