package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderUnavailableException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class ChatProviderFactory {

    private final Map<String, ChatProvider> providers = new java.util.HashMap<>();

    public ChatProviderFactory(List<ChatProvider> providerList) {
        providerList.forEach(provider -> providers.put(provider.provider().toUpperCase(Locale.ROOT), provider));
    }

    public ChatProvider get(ModelEntity model) {
        ChatProvider provider = providers.get(model.getProvider().toUpperCase(Locale.ROOT));
        if (provider == null) {
            throw new ProviderUnavailableException("Unknown chat provider: " + model.getProvider());
        }
        if (!provider.available()) {
            throw new ProviderUnavailableException(
                    "Provider " + model.getProvider() + " is not configured. "
                            + "Set the corresponding API key or enable the local profile.");
        }
        return provider;
    }
}
