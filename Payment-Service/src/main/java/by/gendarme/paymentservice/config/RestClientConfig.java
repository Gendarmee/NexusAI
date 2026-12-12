package by.gendarme.paymentservice.config;

import by.gendarme.shared.security.Headers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient billingRestClient(
            @Value("${nexus.payments.billing-service-url}") String billingServiceUrl,
            @Value("${nexus.internal-token}") String internalToken) {
        return RestClient.builder()
                .baseUrl(billingServiceUrl)
                .defaultHeader(Headers.INTERNAL_TOKEN, internalToken)
                .build();
    }
}
