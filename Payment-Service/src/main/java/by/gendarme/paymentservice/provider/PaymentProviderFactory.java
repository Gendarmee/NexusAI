package by.gendarme.paymentservice.provider;

import by.gendarme.paymentservice.entity.enums.PaymentProviderType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PaymentProviderFactory {

    private final Map<PaymentProviderType, PaymentProvider> providers;

    public PaymentProviderFactory(List<PaymentProvider> providerList) {
        this.providers = new EnumMap<>(PaymentProviderType.class);
        providerList.forEach(provider -> providers.put(provider.type(), provider));
    }

    public PaymentProvider get(PaymentProviderType type) {
        PaymentProvider provider = providers.get(type);
        if (provider == null) {
            throw new IllegalArgumentException("Unsupported payment provider: " + type);
        }
        return provider;
    }

    public boolean enabled(PaymentProviderType type) {
        PaymentProvider provider = providers.get(type);
        return provider != null && provider.enabled();
    }
}
