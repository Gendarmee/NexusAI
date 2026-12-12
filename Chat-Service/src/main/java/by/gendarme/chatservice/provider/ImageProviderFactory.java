package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class ImageProviderFactory {

    private final Map<String, ImageProvider> providers = new HashMap<>();

    public ImageProviderFactory(List<ImageProvider> providerList) {
        providerList.forEach(provider -> providers.put(provider.provider().toUpperCase(Locale.ROOT), provider));
    }

    public ImageProvider get(ModelEntity model) {
        ImageProvider provider = providers.get(model.getProvider().toUpperCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderUnavailableException("Unknown image provider: " + model.getProvider());
        }
        if (!provider.available()) {
            throw new ProviderUnavailableException(
                    "Image provider " + model.getProvider() + " is not configured");
        }
        return provider;
    }
}
